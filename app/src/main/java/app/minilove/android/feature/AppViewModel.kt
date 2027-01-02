package app.minilove.android.feature

import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.minilove.android.R
import app.minilove.android.data.CoupleRepository
import app.minilove.android.data.ImportedPhoto
import app.minilove.android.data.PairingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel @Inject constructor(val pairing: PairingRepository, val couple: CoupleRepository) : ViewModel() {
    val pairingState = pairing.state
    val coupleState = couple.state

    private val _notices = Channel<Int>(Channel.CONFLATED)
    /** Short messages for the person, as string resources. */
    val notices = _notices.receiveAsFlow()

    private val photos = object : LruCache<String, ByteArray>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray) = value.size
    }

    suspend fun photo(file: String): ByteArray? = photos[file] ?: couple.photo(file)?.also { photos.put(file, it) }

    fun run(action: suspend () -> Unit) {
        viewModelScope.launch { action() }
    }

    /** For actions that answer false when they could not be done. */
    private fun tryTo(failure: Int, action: suspend () -> Boolean) = run { if (!action()) _notices.trySend(failure) }

    fun notice(text: Int) {
        _notices.trySend(text)
    }

    fun sendPhotos(uris: List<Uri>) = tryTo(R.string.media_unreadable) { couple.sendPhotos(uris) }
    fun addMemories(uris: List<Uri>) = tryTo(R.string.media_unreadable) { couple.addMemories(uris) }
    fun setPicture(picture: ImportedPhoto?) = run { couple.setPicture(picture) }
    fun nudge() = tryTo(R.string.nudge_failed) { couple.nudge() }
    fun endPairing() = tryTo(R.string.problem_offline) { pairing.endPairing() }

    fun leaveEndedCouple() = run {
        photos.evictAll()
        pairing.leaveEndedCouple()
    }
}
