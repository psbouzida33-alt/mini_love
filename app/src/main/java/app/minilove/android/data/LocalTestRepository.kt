package app.minilove.android.data

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.LocalMedia
import app.minilove.android.core.model.Memory
import app.minilove.android.core.model.Message
import app.minilove.android.core.model.MessageStatus
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Test version: one phone, no network, no encryption. It plays the partner's side so that every
 * screen can be tried. Steps 3 to 5 of the build plan replace it.
 */
@Singleton
class LocalTestRepository @Inject constructor(@param:ApplicationContext private val context: Context) : CoupleRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }
    private val store = AtomicFile(File(context.filesDir, "test-state.json"))
    private val mediaFolder = File(context.filesDir, "test-media")
    private val importer = MediaImporter(context, mediaFolder)
    private val replies = listOf("❤️", "I was just thinking about you", "Call me later?", "Haha, yes", "Miss you too")

    private val _state = MutableStateFlow<CoupleState?>(null)
    override val state: StateFlow<CoupleState?> = _state.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            val saved = runCatching {
                json.decodeFromString<CoupleState>(store.readFully().decodeToString())
            }.getOrDefault(CoupleState())
            _state.value = saved
            saved.messages.filter { it.isMine && it.status != MessageStatus.SEEN }.forEach { playPartner(it.id) }
            _state.filterNotNull().conflate().collect { current ->
                save(current)
                delay(200)
            }
        }
    }

    private fun save(current: CoupleState) {
        val output = store.startWrite()
        try {
            output.write(json.encodeToString(current).encodeToByteArray())
            store.finishWrite(output)
        } catch (_: java.io.IOException) {
            store.failWrite(output)
        }
    }

    override fun update(change: (CoupleState) -> CoupleState) = _state.update { it?.let(change) }

    override fun sendText(text: String) {
        if (text.isNotBlank()) send(Message(newId(), isMine = true, sentAt = now(), text = text.trim()))
    }

    override suspend fun sendMedia(uris: List<Uri>): Boolean = import(uris) {
        send(Message(newId(), isMine = true, sentAt = now(), media = it))
    }

    private fun send(message: Message) {
        update { it.copy(messages = it.messages + message) }
        playPartner(message.id)
    }

    /** Sent, delivered and seen arrive one after the other, as they will with a real partner. */
    private fun playPartner(id: String) {
        scope.launch {
            delay(600)
            change(id) { it.copy(status = maxOf(it.status, MessageStatus.SENT)) }
            delay(900)
            change(id) { it.copy(status = maxOf(it.status, MessageStatus.DELIVERED), deliveredAt = it.deliveredAt ?: now()) }
            delay(2000)
            change(id) { it.copy(status = MessageStatus.SEEN, seenAt = now()) }
        }
    }

    private fun change(id: String, edit: (Message) -> Message) =
        update { s -> s.copy(messages = s.messages.map { if (it.id == id) edit(it) else it }) }

    override fun deleteForBoth(messageId: String) = change(messageId) { it.copy(text = "", media = null, deleted = true) }

    override fun markAllSeen() = update { s ->
        if (s.unread == 0) s else s.copy(messages = s.messages.map { if (!it.isMine && it.seenAt == null) it.copy(seenAt = now()) else it })
    }

    override fun nudge() = update { it.copy(lastNudgeAt = now()) }

    override fun saveToMemories(messageId: String) = update { s ->
        val message = s.messages.find { it.id == messageId }
        val media = message?.media
        if (media == null || s.memories.any { it.media.file == media.file }) {
            s
        } else {
            s.copy(memories = s.memories + Memory(newId(), message.sentAt, media))
        }
    }

    override suspend fun addMemories(uris: List<Uri>): Boolean = import(uris) { media ->
        update { it.copy(memories = it.memories + Memory(newId(), now(), media)) }
    }

    override fun removeMemory(memoryId: String) =
        update { s -> s.copy(memories = s.memories.filterNot { it.id == memoryId }) }

    override fun receiveTestMessage() = update { s ->
        val text = replies[s.messages.count { !it.isMine } % replies.size]
        s.copy(messages = s.messages + Message(newId(), false, now(), text, status = MessageStatus.DELIVERED))
    }

    override fun file(name: String) = File(mediaFolder, name)

    override fun find(mediaFile: String): LocalMedia? = _state.value?.let { s ->
        (s.messages.mapNotNull { it.media } + s.memories.map { it.media }).find { it.file == mediaFile }
    }

    /** Returns false if any file could not be read. */
    private suspend fun import(uris: List<Uri>, use: (LocalMedia) -> Unit): Boolean {
        val imported = withContext(Dispatchers.IO) { uris.map(importer::import) }
        imported.filterNotNull().forEach(use)
        return null !in imported
    }

    private fun newId() = UUID.randomUUID().toString()
    private fun now() = System.currentTimeMillis()
}

@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {
    @Binds
    fun coupleRepository(repository: LocalTestRepository): CoupleRepository
}
