package app.minilove.android.feature

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.minilove.android.data.CoupleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Shared by the test version's screens. Each screen gets its own once real messaging exists. */
@HiltViewModel
class CoupleViewModel @Inject constructor(val repository: CoupleRepository) : ViewModel() {
    val state = repository.state

    private val _mediaFailed = MutableStateFlow(false)
    val mediaFailed = _mediaFailed.asStateFlow()

    fun sendMedia(uris: List<Uri>) = add(uris, repository::sendMedia)
    fun addMemories(uris: List<Uri>) = add(uris, repository::addMemories)
    fun onMediaFailureShown() { _mediaFailed.value = false }

    private fun add(uris: List<Uri>, action: suspend (List<Uri>) -> Boolean) {
        if (uris.isNotEmpty()) viewModelScope.launch { if (!action(uris)) _mediaFailed.value = true }
    }
}
