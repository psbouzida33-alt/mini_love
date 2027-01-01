package app.minilove.android.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.minilove.android.core.update.UpdateManager
import app.minilove.android.core.update.UpdateState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class UpdateViewModel @Inject constructor(private val updates: UpdateManager) : ViewModel() {
    val state: StateFlow<UpdateState> = updates.state

    fun onUpdate() {
        viewModelScope.launch { updates.start() }
    }

    fun onResume() {
        viewModelScope.launch {
            // Back from Android's settings with the permission given: carry on without another tap.
            if (state.value is UpdateState.NeedsPermission && updates.canInstall()) updates.start()
            updates.checkIfDue()
        }
    }
}
