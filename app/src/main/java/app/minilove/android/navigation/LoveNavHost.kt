package app.minilove.android.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.ui.rememberOnline
import app.minilove.android.feature.AppViewModel
import app.minilove.android.feature.chat.ChatScreen
import app.minilove.android.feature.home.HomeScreen
import app.minilove.android.feature.memories.MemoriesScreen
import app.minilove.android.feature.settings.SettingsActions
import app.minilove.android.feature.settings.SettingsScreen
import app.minilove.android.feature.update.UpdateCardRoute
import app.minilove.android.feature.viewer.PhotoViewerScreen

@Composable
fun LoveNavHost(state: CoupleState, viewModel: AppViewModel) {
    val couple = viewModel.couple
    val online by rememberOnline()
    val nav = rememberNavController()
    val openPhoto = { file: String -> nav.navigate(ViewerRoute(file)) { launchSingleTop = true } }
    NavHost(nav, startDestination = HomeRoute) {
        composable<HomeRoute> {
            HomeScreen(
                state = state,
                onNudge = { viewModel.nudge() },
                onMood = couple::setMood,
                onOpenChat = dropUnlessResumed { nav.navigate(ChatRoute) },
                onOpenMemories = dropUnlessResumed { nav.navigate(MemoriesRoute) },
                onOpenSettings = dropUnlessResumed { nav.navigate(SettingsRoute) },
                photo = viewModel::photo,
                online = online,
                updateCard = { UpdateCardRoute() },
            )
        }
        composable<ChatRoute> {
            ChatScreen(
                state = state,
                photo = viewModel::photo,
                online = online,
                onBack = dropUnlessResumed { nav.popBackStack() },
                onSend = couple::sendText,
                onSendMedia = { viewModel.sendPhotos(it) },
                onSeen = couple::markAllSeen,
                onDelete = couple::deleteForBoth,
                onSaveToMemories = couple::saveToMemories,
                onOpenMedia = openPhoto,
                onRetry = couple::retry,
                onRestore = dropUnlessResumed { nav.navigate(SettingsRoute) },
            )
        }
        composable<MemoriesRoute> {
            MemoriesScreen(
                memories = state.memories,
                photo = viewModel::photo,
                onBack = dropUnlessResumed { nav.popBackStack() },
                onAdd = { viewModel.addMemories(it) },
                onRemove = couple::removeMemory,
                onOpenMedia = openPhoto,
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(
                state,
                SettingsActions(
                    onName = couple::setName,
                    onPicture = { viewModel.setPicture(it) },
                    onStartDay = couple::setStartDay,
                    onSymbol = couple::setSeenSymbol,
                    onTheme = couple::setTheme,
                    onShowPet = couple::setShowPet,
                    onEndPairing = { viewModel.endPairing() },
                ),
                onBack = dropUnlessResumed { nav.popBackStack() },
            )
        }
        composable<ViewerRoute> { entry ->
            val file = entry.toRoute<ViewerRoute>().file
            val photo = state.messages.firstNotNullOfOrNull { m -> m.photo?.takeIf { it.file == file } }
                ?: state.memories.firstNotNullOfOrNull { m -> m.photo.takeIf { it.file == file } }
            if (photo != null) PhotoViewerScreen(photo, viewModel::photo, onBack = dropUnlessResumed { nav.popBackStack() })
        }
    }
}
