package app.minilove.android.feature.update

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.minilove.android.R
import app.minilove.android.core.ui.components.PrimaryButton
import app.minilove.android.core.update.UpdateProblem
import app.minilove.android.core.update.UpdateState

@Composable
fun UpdateCardRoute(modifier: Modifier = Modifier, viewModel: UpdateViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    UpdateCard(
        state = state,
        onUpdate = viewModel::onUpdate,
        onAllow = {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()),
            )
        },
        modifier = modifier,
    )
}

/** Draws nothing when the app is up to date. */
@Composable
fun UpdateCard(state: UpdateState, onUpdate: () -> Unit, onAllow: () -> Unit, modifier: Modifier = Modifier) {
    val info = when (state) {
        UpdateState.None -> return
        is UpdateState.Available -> state.info
        is UpdateState.NeedsPermission -> state.info
        is UpdateState.Downloading -> state.info
        is UpdateState.Installing -> state.info
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.update_title, info.versionName), style = MaterialTheme.typography.titleLarge)
            when (state) {
                is UpdateState.Available -> {
                    val message = when (state.problem) {
                        UpdateProblem.FAILED -> stringResource(R.string.update_failed)
                        UpdateProblem.BLOCKED -> stringResource(R.string.update_blocked)
                        null -> info.notes
                    }
                    if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodyLarge)
                    PrimaryButton(
                        stringResource(if (state.problem != null) R.string.update_retry else R.string.update_start),
                        onUpdate,
                    )
                }
                is UpdateState.NeedsPermission -> {
                    Text(stringResource(R.string.update_permission), style = MaterialTheme.typography.bodyLarge)
                    PrimaryButton(stringResource(R.string.update_allow), onAllow)
                }
                is UpdateState.Downloading -> {
                    Text(
                        stringResource(R.string.update_downloading, (state.progress * 100).toInt()),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = MaterialTheme.colorScheme.surface,
                    )
                }
                else -> Text(stringResource(R.string.update_installing), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
