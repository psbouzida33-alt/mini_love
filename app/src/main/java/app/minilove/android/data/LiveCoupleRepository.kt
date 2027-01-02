package app.minilove.android.data

import android.content.Context
import android.net.Uri
import app.minilove.android.core.crypto.CoupleKey
import app.minilove.android.core.crypto.LocalVault
import app.minilove.android.core.crypto.PayloadContext
import app.minilove.android.core.crypto.decode
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.Memory
import app.minilove.android.core.model.Message
import app.minilove.android.core.model.MessageStatus
import app.minilove.android.core.model.Mood
import app.minilove.android.core.model.PetSize
import app.minilove.android.core.model.Photo
import app.minilove.android.core.model.SeenSymbol
import app.minilove.android.core.model.ThemeChoice
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.google.firebase.firestore.snapshots
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Date
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable

/** This phone's copy of the chat, and what still has to be sent. Stored encrypted. */
@Serializable
internal data class Stored(
    val coupleId: String,
    val couple: CoupleState,
    val cursor: Long = 0,
    val profileChanged: Boolean = true,
    val settingsChanged: Boolean = false,
    val removedMemories: Set<String> = emptySet(),
)

/** Sends and receives while the app is open. Content leaves the phone only encrypted. */
@Singleton
class LiveCoupleRepository internal constructor(
    context: Context,
    private val firestore: FirebaseFirestore,
    private val vault: LocalVault,
    private val pairing: PairingRepository,
    private val scope: CoroutineScope,
) : CoupleRepository {
    @Inject constructor(
        @ApplicationContext context: Context, firestore: FirebaseFirestore, vault: LocalVault, pairing: PairingRepository,
    ) : this(context, firestore, vault, pairing, CoroutineScope(SupervisorJob() + Dispatchers.Default))

    private val importer = PhotoImporter(context)
    private val stored = MutableStateFlow<Stored?>(null)
    override val state: StateFlow<CoupleState?> =
        stored.map { it?.couple }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    private val active = MutableStateFlow(emptySet<ActiveReason>())
    private val work = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            pairing.state.map { (it as? PairingState.Paired)?.session }.distinctUntilChanged().collectLatest { session ->
                if (session == null) stored.value = null else run(session)
            }
        }
    }

    override fun setActive(reason: ActiveReason, active: Boolean) =
        this.active.update { if (active) it + reason else it - reason }

    private suspend fun run(session: Session): Unit = coroutineScope {
        val link = Link(session)
        val saved = vault.read(STATE)?.let {
            runCatching { payloadJson.decodeFromString<Stored>(it.decodeToString()) }.getOrNull()
        }?.takeIf { it.coupleId == session.coupleId }
        stored.value = saved ?: Stored(session.coupleId!!, CoupleState(myName = session.name, partnerName = session.partnerName))
        launch(Dispatchers.IO) {
            stored.filterNotNull().conflate().collect {
                vault.write(STATE, payloadJson.encodeToString(it).encodeToByteArray())
                delay(200)
            }
        }
        launch { active.map { it.isNotEmpty() }.distinctUntilChanged().collectLatest { if (it) coroutineScope { link.connect(this) } } }
    }

    private inner class Link(session: Session) {
        val me = session.uid
        val partner = session.partnerId!!
        val coupleId = session.coupleId!!
        val key = CoupleKey.import(session.coupleKey!!.decode())
        val couple = firestore.collection("couples").document(coupleId)

        fun place(collection: String, id: String, author: String) = PayloadContext(coupleId, collection, id, author)
        fun seal(bytes: ByteArray, place: PayloadContext): Blob = Blob.fromBytes(key.encrypt(bytes, place))

        /** Null if this phone's key does not open it. */
        inline fun <reified T> open(doc: DocumentSnapshot, place: PayloadContext): Pair<T, ByteArray>? = runCatching {
            unpack<T>(key.decrypt(doc.getBlob("payload")!!.toBytes(), place))
        }.getOrNull()

        fun connect(scope: CoroutineScope) {
            scope.listen({
                // Two minutes of overlap catch messages that were written at nearly the same moment.
                val from = Timestamp(Date((stored.value!!.cursor - 120_000).coerceAtLeast(0)))
                couple.collection("messages").whereGreaterThan("updatedAt", from).orderBy("updatedAt").snapshots()
            }) { snapshot ->
                snapshot.documentChanges.filter { it.type != DocumentChange.Type.REMOVED }.map { it.document }
                    .filter { !it.metadata.hasPendingWrites() }.forEach(::receive)
                work.trySend(Unit)
            }
            scope.listen({ couple.collection("memories").snapshots() }) { snapshot ->
                if (!snapshot.metadata.isFromCache) receiveMemories(snapshot.documents)
            }
            scope.listen({ couple.collection("profiles").document(partner).snapshots() }, ::receiveProfile)
            scope.listen({ couple.collection("shared").document("settings").snapshots() }, ::receiveSettings)
            scope.listen({ couple.collection("nudges").document(partner).snapshots() }) { doc ->
                doc.getTimestamp("lastSentAt")?.let { at -> change { it.copy(partnerNudgeAt = at.toDate().time) } }
            }
            work.trySend(Unit)
            scope.launch {
                var pause = 1000L
                for (signal in work) {
                    try {
                        sendAll()
                        pause = 1000L
                    } catch (e: Exception) {
                        if (e is kotlin.coroutines.cancellation.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                        delay(pause) // No connection, most likely. Try again, more and more slowly.
                        pause = (pause * 2).coerceAtMost(30_000)
                        work.trySend(Unit)
                    }
                }
            }
        }

        private fun <T> CoroutineScope.listen(source: () -> Flow<T>, onChange: suspend (T) -> Unit) = launch {
            while (true) {
                try {
                    source().collect { onChange(it) }
                } catch (_: FirebaseFirestoreException) {
                    delay(5000)
                }
            }
        }

        private fun DocumentSnapshot.time(field: String) = getTimestamp(field)?.toDate()?.time

        private fun receive(doc: DocumentSnapshot) {
            val author = doc.getString("senderId") ?: return
            val mine = author == me
            val known = stored.value?.couple?.messages?.find { it.id == doc.id }
            val deleted = doc.time("deletedAt") != null || (known?.deleted == true)
            var message = known ?: Message(doc.id, mine, 0)
            if (deleted) {
                message.photo?.let { vault.delete(it.file) }
                message = message.copy(text = "", photo = null, deleted = true, reported = doc.time("deletedAt") != null || !mine)
            } else if (known == null || known.unreadable) {
                val content = open<MessageContent>(doc, place("messages", doc.id, author))
                message = if (content == null) {
                    message.copy(unreadable = true)
                } else {
                    val (header, jpeg) = content
                    val photo = header.photo?.let { size -> Photo("photo-${doc.id}", size.width, size.height).also { vault.write(it.file, jpeg) } }
                    message.copy(text = header.text, photo = photo, unreadable = false)
                }
            }
            val delivered = doc.time("deliveredAt")
            val seen = doc.time("seenAt")
            message = message.copy(
                sentAt = doc.time("createdAt") ?: message.sentAt,
                deliveredAt = delivered,
                seenAt = seen ?: message.seenAt,
                status = when {
                    seen != null -> MessageStatus.SEEN
                    delivered != null -> MessageStatus.DELIVERED
                    else -> MessageStatus.SENT
                },
                reported = if (!mine && !deleted) seen != null || message.seenAt == null else message.reported,
            )
            stored.update { s ->
                s?.copy(
                    couple = s.couple.copy(messages = s.couple.messages.filter { it.id != message.id }.plus(message).inOrder()),
                    cursor = maxOf(s.cursor, doc.time("updatedAt") ?: 0),
                )
            }
        }

        private fun receiveMemories(docs: List<DocumentSnapshot>) {
            val known = stored.value?.couple?.memories.orEmpty()
            val arrived = docs.filter { doc -> known.none { it.id == doc.id } }.mapNotNull { doc ->
                val author = doc.getString("addedBy") ?: return@mapNotNull null
                val (header, jpeg) = open<MemoryContent>(doc, place("memories", doc.id, author)) ?: return@mapNotNull null
                val photo = Photo("memory-${doc.id}", header.photo.width, header.photo.height).also { vault.write(it.file, jpeg) }
                Memory(doc.id, header.addedAt, photo)
            }
            val ids = docs.map { it.id }.toSet()
            known.filter { it.uploaded && it.id !in ids }.forEach { vault.delete(it.photo.file) }
            stored.update { s ->
                s?.copy(couple = s.couple.copy(memories = (s.couple.memories.filter { !it.uploaded || it.id in ids } + arrived).filter { it.id !in s.removedMemories }))
            }
        }

        private fun receiveProfile(doc: DocumentSnapshot) {
            val (header, jpeg) = open<ProfileContent>(doc, place("profiles", partner, partner)) ?: return
            val picture = header.picture?.let { size ->
                // A new file name each time, so the screens notice that the picture changed.
                Photo("partner-${jpeg.contentHashCode()}", size.width, size.height).also { vault.write(it.file, jpeg) }
            }
            val old = stored.value?.couple?.partnerPicture
            change { it.copy(partnerName = header.name, partnerMood = header.mood, partnerPicture = picture) }
            if (old != null && old.file != picture?.file) vault.delete(old.file)
        }

        private fun receiveSettings(doc: DocumentSnapshot) {
            val (header, _) = open<SettingsContent>(doc, place("shared", "settings", "shared")) ?: return
            stored.update { s ->
                if (s == null || s.settingsChanged) s
                else s.copy(couple = s.couple.copy(startEpochDay = header.startEpochDay, seenSymbol = header.seenSymbol))
            }
        }

        private suspend fun transaction(action: (com.google.firebase.firestore.Transaction) -> Unit) =
            withTimeout(30_000) { firestore.runTransaction { action(it); null }.await() }

        /** Transactions fail at once without a connection, and a repeated one changes nothing. */
        private suspend fun sendAll() {
            val now = FieldValue.serverTimestamp()
            fun snapshot() = stored.value!!
            val messages = couple.collection("messages")

            for (message in snapshot().couple.messages.filter { it.isMine && !it.deleted && it.status == MessageStatus.SENDING }) {
                val size = message.photo?.let { PhotoSize(it.width, it.height) }
                val content = pack(MessageContent(message.text, size), message.photo?.let { vault.read(it.file) })
                val payload = seal(content, place("messages", message.id, me))
                try {
                    transaction {
                        val target = messages.document(message.id)
                        if (!it.get(target).exists()) it.set(target, mapOf(
                            "senderId" to me, "payload" to payload, "createdAt" to now, "updatedAt" to now,
                            "deliveredAt" to null, "seenAt" to null, "deletedAt" to null,
                        ))
                    }
                    edit(message.id) { if (it.status == MessageStatus.SENDING) it.copy(status = MessageStatus.SENT) else it }
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != Code.PERMISSION_DENIED && e.code != Code.INVALID_ARGUMENT) throw e
                    edit(message.id) { it.copy(status = MessageStatus.FAILED) }
                }
            }

            for (message in snapshot().couple.messages.filter { it.isMine && it.deleted && !it.reported }) {
                transaction {
                    val target = messages.document(message.id)
                    val doc = it.get(target)
                    if (doc.exists() && doc.getTimestamp("deletedAt") == null) {
                        it.update(target, mapOf("payload" to null, "deletedAt" to now, "updatedAt" to now))
                    }
                }
                edit(message.id) { it.copy(reported = true) }
            }

            val receipts = snapshot().couple.messages.filter { !it.isMine && !it.unreadable && (it.deliveredAt == null || !it.reported) }
            for (group in receipts.chunked(50)) {
                transaction { t ->
                    val docs = group.map { it to t.get(messages.document(it.id)) }
                    for ((message, doc) in docs) {
                        if (!doc.exists()) continue
                        val news = buildMap<String, Any> {
                            if (doc.getTimestamp("deliveredAt") == null) put("deliveredAt", now)
                            if (message.seenAt != null && doc.getTimestamp("seenAt") == null) put("seenAt", now)
                        }
                        if (news.isNotEmpty()) t.update(doc.reference, news + ("updatedAt" to now))
                    }
                }
                group.forEach { done ->
                    edit(done.id) { it.copy(deliveredAt = it.deliveredAt ?: System.currentTimeMillis(), reported = it.reported || it.seenAt == done.seenAt) }
                }
            }

            for (memory in snapshot().couple.memories.filter { !it.uploaded }) {
                val content = pack(MemoryContent(memory.addedAt, PhotoSize(memory.photo.width, memory.photo.height)), vault.read(memory.photo.file))
                val payload = seal(content, place("memories", memory.id, me))
                transaction {
                    val target = couple.collection("memories").document(memory.id)
                    if (!it.get(target).exists()) it.set(target, mapOf("addedBy" to me, "payload" to payload, "createdAt" to now))
                }
                change { s -> s.copy(memories = s.memories.map { if (it.id == memory.id) it.copy(uploaded = true) else it }) }
            }
            for (id in snapshot().removedMemories) {
                transaction { it.delete(couple.collection("memories").document(id)) }
                stored.update { s -> s?.copy(removedMemories = s.removedMemories - id) }
            }

            if (snapshot().profileChanged) {
                val sent = snapshot().couple
                val picture = sent.myPicture
                val content = pack(
                    ProfileContent(sent.myName, sent.mood, picture?.let { PhotoSize(it.width, it.height) }),
                    picture?.let { vault.read(it.file) },
                )
                val payload = seal(content, place("profiles", me, me))
                transaction { it.set(couple.collection("profiles").document(me), mapOf("payload" to payload, "updatedAt" to now)) }
                stored.update { s ->
                    val same = s != null && s.couple.myName == sent.myName && s.couple.mood == sent.mood && s.couple.myPicture == picture
                    if (same) s.copy(profileChanged = false) else s
                }
            }
            if (snapshot().settingsChanged) {
                val sent = SettingsContent(snapshot().couple.startEpochDay, snapshot().couple.seenSymbol)
                val payload = seal(pack(sent), place("shared", "settings", "shared"))
                transaction { it.set(couple.collection("shared").document("settings"), mapOf("payload" to payload, "updatedAt" to now)) }
                stored.update { s ->
                    if (s != null && SettingsContent(s.couple.startEpochDay, s.couple.seenSymbol) == sent) s.copy(settingsChanged = false) else s
                }
            }
        }
    }

    private fun List<Message>.inOrder() = sortedWith(compareBy({ it.status == MessageStatus.SENDING || it.status == MessageStatus.FAILED }, { it.sentAt }))

    private fun change(edit: (CoupleState) -> CoupleState) = stored.update { s -> s?.copy(couple = edit(s.couple)) }

    private fun edit(id: String, change: (Message) -> Message) =
        change { s -> s.copy(messages = s.messages.map { if (it.id == id) change(it) else it }.inOrder()) }

    private fun changeAndSend(edit: (Stored) -> Stored) {
        stored.update { it?.let(edit) }
        work.trySend(Unit)
    }

    private fun newId() = UUID.randomUUID().toString()
    private fun now() = System.currentTimeMillis()

    override fun sendText(text: String) {
        if (text.isNotBlank()) send(Message(newId(), isMine = true, sentAt = now(), text = text.trim().take(8000)))
    }

    private fun send(message: Message) =
        changeAndSend { it.copy(couple = it.couple.copy(messages = it.couple.messages + message)) }

    private suspend fun import(uris: List<Uri>, use: (ImportedPhoto) -> Unit): Boolean = withContext(Dispatchers.IO) {
        uris.map { uri -> importer.import(uri)?.also(use) }.none { it == null }
    }

    override suspend fun sendPhotos(uris: List<Uri>) = import(uris) { picked ->
        val id = newId()
        vault.write("photo-$id", picked.jpeg)
        send(Message(id, isMine = true, sentAt = now(), photo = Photo("photo-$id", picked.width, picked.height)))
    }

    override fun retry(messageId: String) {
        edit(messageId) { if (it.status == MessageStatus.FAILED) it.copy(status = MessageStatus.SENDING) else it }
        work.trySend(Unit)
    }

    override fun deleteForBoth(messageId: String) {
        stored.value?.couple?.messages?.find { it.id == messageId }?.photo?.let { vault.delete(it.file) }
        edit(messageId) { it.copy(text = "", photo = null, deleted = true, reported = false) }
        work.trySend(Unit)
    }

    override fun markAllSeen() {
        if ((stored.value?.couple?.unread ?: 0) == 0) return
        change { s ->
            s.copy(messages = s.messages.map {
                if (!it.isMine && !it.unreadable && !it.deleted && it.seenAt == null) it.copy(seenAt = now(), reported = false) else it
            })
        }
        work.trySend(Unit)
    }

    /** Never queued: a late nudge has lost its meaning. */
    override suspend fun nudge(): Boolean {
        val session = (pairing.state.value as? PairingState.Paired)?.session ?: return false
        val target = firestore.collection("couples").document(session.coupleId!!).collection("nudges").document(session.uid)
        val sent = runCatching {
            withTimeout(10_000) { firestore.runTransaction { it.set(target, mapOf("lastSentAt" to FieldValue.serverTimestamp())) }.await() }
        }.isSuccess
        if (sent) change { it.copy(lastNudgeAt = now()) }
        return sent
    }

    private fun addMemory(jpeg: ByteArray, width: Int, height: Int, at: Long, id: String = newId()) {
        vault.write("memory-$id", jpeg)
        val memory = Memory(id, at, Photo("memory-$id", width, height), uploaded = false)
        changeAndSend { it.copy(couple = it.couple.copy(memories = it.couple.memories + memory)) }
    }

    override fun saveToMemories(messageId: String) {
        val message = stored.value?.couple?.messages?.find { it.id == messageId } ?: return
        val photo = message.photo ?: return
        // The message's own ID, so that both partners saving it still gives one memory.
        if (stored.value?.couple?.memories?.any { it.id == messageId } == true) return
        scope.launch(Dispatchers.IO) { vault.read(photo.file)?.let { addMemory(it, photo.width, photo.height, message.sentAt, messageId) } }
    }

    override suspend fun addMemories(uris: List<Uri>) = import(uris) { addMemory(it.jpeg, it.width, it.height, now()) }

    override fun removeMemory(memoryId: String) {
        vault.delete("memory-$memoryId")
        changeAndSend { s ->
            s.copy(
                couple = s.couple.copy(memories = s.couple.memories.filterNot { it.id == memoryId }),
                removedMemories = s.removedMemories + memoryId,
            )
        }
    }

    override suspend fun photo(file: String): ByteArray? = withContext(Dispatchers.IO) { vault.read(file) }

    private fun changeProfile(edit: (CoupleState) -> CoupleState) =
        changeAndSend { it.copy(couple = edit(it.couple), profileChanged = true) }

    override fun setName(name: String) = changeProfile { it.copy(myName = name) }
    override fun setMood(mood: Mood?) = changeProfile { it.copy(mood = mood) }

    override suspend fun setPicture(picture: ImportedPhoto?) = withContext(Dispatchers.IO) {
        val photo = picture?.let { Photo("me-${newId()}", it.width, it.height).also { p -> vault.write(p.file, it.jpeg) } }
        stored.value?.couple?.myPicture?.let { vault.delete(it.file) }
        changeProfile { it.copy(myPicture = photo) }
    }

    override fun setStartDay(epochDay: Long?) =
        changeAndSend { it.copy(couple = it.couple.copy(startEpochDay = epochDay), settingsChanged = true) }

    override fun setSeenSymbol(symbol: SeenSymbol) =
        changeAndSend { it.copy(couple = it.couple.copy(seenSymbol = symbol), settingsChanged = true) }

    override fun setTheme(theme: ThemeChoice) = change { it.copy(theme = theme) }
    override fun setShowPet(show: Boolean) = change { it.copy(showPet = show) }
    override fun setOutside(outside: Boolean) = change { it.copy(outside = outside) }
    override fun setPetSize(size: PetSize) = change { it.copy(petSize = size) }

    private companion object {
        const val STATE = "couple"
    }
}
