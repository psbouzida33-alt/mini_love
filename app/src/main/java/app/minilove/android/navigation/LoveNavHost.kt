package app.minilove.android.navigation

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.minilove.android.R
import app.minilove.android.core.model.CoupleState
import app.minilove.android.feature.CoupleViewModel
import app.minilove.android.feature.chat.ChatScreen
import app.minilove.android.feature.home.HomeScreen
import app.minilove.android.feature.memories.MemoriesScreen
import app.minilove.android.feature.settings.SettingsScreen
import app.minilove.android.feature.update.UpdateCardRoute
import app.minilove.android.feature.viewer.MediaViewerScreen
import app.minilove.android.feature.welcome.WelcomeScreen

@Composable
fun LoveNavHost(state: CoupleState, viewModel: CoupleViewModel) {
    val couple = viewModel.repository
    if (state.myName.isEmpty()) {
        WelcomeScreen { mine, partner -> couple.update { it.copy(myName = mine, partnerName = partner) } }
        return
    }
    val mediaFailed by viewModel.mediaFailed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val failure = stringResource(R.string.media_unreadable)
    LaunchedEffect(mediaFailed) {
        if (mediaFailed) {
            Toast.makeText(context, failure, Toast.LENGTH_LONG).show()
            viewModel.onMediaFailureShown()
        }
    }
    val nav = rememberNavController()
    val openMedia = { file: String -> nav.navigate(ViewerRoute(file)) { launchSingleTop = true } }
    NavHost(nav, startDestination = HomeRoute) {
        composable<HomeRoute> {
            HomeScreen(
                state = state,
                onNudge = couple::nudge,
                onMood = { mood -> couple.update { it.copy(mood = mood) } },
                onOpenChat = dropUnlessResumed { nav.navigate(ChatRoute) },
                onOpenMemories = dropUnlessResumed { nav.navigate(MemoriesRoute) },
                onOpenSettings = dropUnlessResumed { nav.navigate(SettingsRoute) },
                updateCard = { UpdateCardRoute() },
            )
        }
        composable<ChatRoute> {
            ChatScreen(
                state = state,
                file = couple::file,
                onBack = dropUnlessResumed { nav.popBackStack() },
                onSend = couple::sendText,
                onSendMedia = viewModel::sendMedia,
                onSeen = couple::markAllSeen,
                onDelete = couple::deleteForBoth,
                onSaveToMemories = couple::saveToMemories,
                onOpenMedia = openMedia,
                onTestReply = couple::receiveTestMessage,
            )
        }
        composable<MemoriesRoute> {
            MemoriesScreen(
                memories = state.memories,
                file = couple::file,
                onBack = dropUnlessResumed { nav.popBackStack() },
                onAdd = viewModel::addMemories,
                onRemove = couple::removeMemory,
                onOpenMedia = openMedia,
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(state, couple::update, onBack = dropUnlessResumed { nav.popBackStack() })
        }
        composable<ViewerRoute> { entry ->
            val name = entry.toRoute<ViewerRoute>().file
            couple.find(name)?.let { media ->
                MediaViewerScreen(media, couple.file(name), onBack = dropUnlessResumed { nav.popBackStack() })
            }
        }
    }
}
