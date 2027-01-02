package app.minilove.android.navigation

import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object ChatRoute
@Serializable data object MemoriesRoute
@Serializable data object SettingsRoute
@Serializable data class ViewerRoute(val file: String)
@Serializable data class FaceRoute(val uri: String)
