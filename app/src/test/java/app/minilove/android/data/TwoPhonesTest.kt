package app.minilove.android.data

import android.graphics.Bitmap
import android.net.Uri
import app.minilove.android.core.crypto.LocalVault
import app.minilove.android.core.model.MessageStatus
import app.minilove.android.core.model.Mood
import app.minilove.android.core.model.SeenSymbol
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.memoryCacheSettings
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** Two complete installations talk through the Firebase emulator with the real rules. Run with .\firebase.ps1 phones */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
@Config(sdk = [35], application = android.app.Application::class)
class TwoPhonesTest {
    private class MemoryVault : LocalVault {
        val files = ConcurrentHashMap<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, content: ByteArray) { files[name] = content }
        override fun delete(name: String) { files.remove(name) }
        override fun clear() = files.clear()
    }

    private val context get() = RuntimeEnvironment.getApplication()

    private inner class Phone(name: String, val vault: MemoryVault = MemoryVault()) {
        val firebase: FirebaseApp = FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder().setProjectId("demo-mini-love").setApplicationId("1:1:android:$name").setApiKey("demo").build(),
            "$name-${System.nanoTime()}",
        )
        val auth = FirebaseAuth.getInstance(firebase).apply { useEmulator("127.0.0.1", 9099) }
        val firestore = FirebaseFirestore.getInstance(firebase).apply {
            useEmulator("127.0.0.1", 8080)
            firestoreSettings = firestoreSettings { setLocalCacheSettings(memoryCacheSettings {}) }
        }
        var scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        var pairing = PairingRepository(auth, firestore, vault, scope)
        var couple = LiveCoupleRepository(context, firestore, vault, pairing, scope).apply { setActive(ActiveReason.APP, true) }

        /** Closes the app and opens it again with what was saved. */
        suspend fun restart() {
            delay(500)
            scope.cancel()
            delay(200)
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            pairing = PairingRepository(auth, firestore, vault, scope)
            couple = LiveCoupleRepository(context, firestore, vault, pairing, scope).apply { setActive(ActiveReason.APP, true) }
        }

        suspend inline fun <reified T : PairingState> reach(): T = withTimeout(20_000) { pairing.state.first { it is T } as T }
        suspend fun sees(what: (app.minilove.android.core.model.CoupleState) -> Boolean) =
            withTimeout(25_000) { couple.state.first { it != null && what(it) }!! }
    }

    private val phones = mutableListOf<Phone>()
    private fun phone(name: String) = Phone(name).also { phones += it }

    private suspend fun Phone.register(name: String) {
        auth.signInAnonymously().await()
        reach<PairingState.NeedsName>()
        pairing.setName(name)
        reach<PairingState.Unpaired>()
    }

    private suspend fun pair(): Pair<Phone, Phone> {
        val alex = phone("alex").also { it.register("Alex") }
        val sam = phone("sam").also { it.register("Sam") }
        alex.pairing.createInvite()
        val invite = alex.reach<PairingState.Inviting>().link
        sam.pairing.join("Join me! $invite bye")
        assertEquals("Sam", alex.reach<PairingState.ConfirmPartner>().name)
        alex.pairing.confirmPartner()
        alex.reach<PairingState.Paired>()
        sam.reach<PairingState.Paired>()
        // The chat screen appears only once the saved chat has loaded.
        alex.sees { true }
        sam.sees { true }
        return alex to sam
    }

    @Before
    fun needsEmulator() = assumeTrue("Needs the Firebase emulator", System.getenv("MINILOVE_EMULATOR") == "1")

    @After
    fun close() = phones.forEach { it.scope.cancel() }

    @Test
    fun aMessageTravelsAndComesBackAsSeen() = runBlocking {
        val (alex, sam) = pair()
        assertEquals("Alex", sam.sees { it.partnerName == "Alex" }.partnerName)
        alex.couple.sendText("Good. Miss you ❤️")
        val received = sam.sees { it.messages.size == 1 }.messages.single()
        assertEquals("Good. Miss you ❤️", received.text)
        assertFalse(received.isMine)
        alex.sees { it.messages.single().status == MessageStatus.DELIVERED }
        sam.couple.markAllSeen()
        assertNotNull(alex.sees { it.messages.single().status == MessageStatus.SEEN }.messages.single().seenAt)

        val raw = alex.firestore.collection("couples").document(alex.reach<PairingState.Paired>().session.coupleId!!)
            .collection("messages").get().await().documents.single().getBlob("payload")!!.toBytes()
        assertFalse("The server must not see the text", raw.decodeToString().contains("Miss"))
    }

    @Test
    fun manyMessagesArriveOnceEachAndInOrderAfterARestart() = runBlocking {
        val (alex, sam) = pair()
        sam.couple.setActive(ActiveReason.APP, false)
        repeat(8) { alex.couple.sendText("message $it") }
        alex.restart()
        repeat(4) { alex.couple.state.first { s -> s != null }; alex.couple.sendText("later $it") }
        sam.couple.setActive(ActiveReason.APP, true)
        val texts = sam.sees { it.messages.size >= 12 }.messages.map { it.text }
        delay(1500)
        assertEquals(texts, sam.couple.state.value!!.messages.map { it.text })
        assertEquals(List(8) { "message $it" } + List(4) { "later $it" }, texts)
    }

    @Test
    fun photosMemoriesMoodAndSettingsReachThePartner() = runBlocking {
        val (alex, sam) = pair()
        val picture = File(context.cacheDir, "test.jpg")
        picture.outputStream().use { Bitmap.createBitmap(2400, 1800, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        assertTrue(alex.couple.sendPhotos(listOf(Uri.fromFile(picture))))
        val message = sam.sees { s -> s.messages.any { it.photo != null } }.messages.single()
        assertEquals(1600 to 1200, message.photo!!.width to message.photo.height)
        assertTrue(alex.couple.photo("photo-${message.id}")!!.contentEquals(sam.couple.photo(message.photo.file)!!))

        sam.couple.saveToMemories(message.id)
        alex.sees { it.memories.size == 1 }
        alex.couple.deleteForBoth(message.id)
        sam.sees { it.messages.single().deleted }
        assertEquals("The memory outlives the message", 1, sam.couple.state.value!!.memories.size)
        alex.couple.removeMemory(message.id)
        sam.sees { it.memories.isEmpty() }

        sam.couple.setMood(Mood("☕", "slow morning", 1))
        sam.couple.setPicture(ImportedPhoto(ByteArray(60_000) { it.toByte() }, 336, 416))
        val seen = alex.sees { it.partnerMood != null && it.partnerPicture != null }
        assertNotNull(alex.couple.photo(seen.partnerPicture!!.file))
        alex.couple.setSeenSymbol(SeenSymbol.MOON)
        alex.couple.setStartDay(20_000)
        sam.sees { it.seenSymbol == SeenSymbol.MOON && it.startEpochDay == 20_000L }
        assertTrue(alex.couple.nudge())
        sam.sees { it.partnerNudgeAt != null }
        assertFalse("Only one nudge in five minutes", alex.couple.nudge())
    }

    @Test
    fun aThirdPersonCannotUseTheInvite() = runBlocking {
        val alex = phone("alex").also { it.register("Alex") }
        val sam = phone("sam").also { it.register("Sam") }
        val eve = phone("eve").also { it.register("Eve") }
        alex.pairing.createInvite()
        val invite = alex.reach<PairingState.Inviting>().link
        sam.pairing.join(invite)
        alex.reach<PairingState.ConfirmPartner>()
        eve.pairing.join(invite)
        assertEquals(PairingProblem.INVITE_GONE, (eve.pairing.state.value as PairingState.Unpaired).problem)
        alex.pairing.cancelInvite()
        assertEquals(PairingProblem.REFUSED, withTimeout(20_000) { sam.pairing.state.first { it is PairingState.Unpaired } as PairingState.Unpaired }.problem)
        alex.pairing.join("hello")
        assertEquals(PairingProblem.NOT_AN_INVITE, (alex.pairing.state.value as PairingState.Unpaired).problem)
    }

    @Test
    fun eitherPersonCanEndItAndStartAgain() = runBlocking {
        val (alex, sam) = pair()
        alex.couple.sendText("bye")
        sam.sees { it.messages.size == 1 }
        assertTrue(sam.pairing.endPairing())
        assertEquals("Only the account and name stay", setOf("session"), sam.vault.files.keys)
        alex.reach<PairingState.Ended>()
        alex.pairing.leaveEndedCouple()
        alex.reach<PairingState.Unpaired>()
        assertEquals(setOf("session"), alex.vault.files.keys)
    }
}
