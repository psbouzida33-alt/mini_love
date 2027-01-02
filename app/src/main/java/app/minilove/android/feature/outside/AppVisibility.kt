package app.minilove.android.feature.outside

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow

/** Whether Mini Love itself is on screen. The characters go indoors then, where Home shows them. */
@Singleton
class AppVisibility @Inject constructor() {
    val visible = MutableStateFlow(false)
}
