package app.minilove.android

import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.minilove.android.core.model.ThemeChoice
import app.minilove.android.core.ui.theme.MiniLoveTheme
import app.minilove.android.data.ActiveReason
import app.minilove.android.data.PairingState
import app.minilove.android.feature.AppViewModel
import app.minilove.android.feature.outside.AppVisibility
import app.minilove.android.feature.outside.CompanionService
import app.minilove.android.feature.pairing.PairingActions
import app.minilove.android.feature.pairing.PairingScreens
import app.minilove.android.navigation.LoveNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var visibility: AppVisibility
    private val viewModel: AppViewModel by viewModels()

    override fun onStart() {
        super.onStart()
        visibility.visible.value = true
        viewModel.couple.setActive(ActiveReason.APP, true)
    }

    override fun onStop() {
        viewModel.couple.setActive(ActiveReason.APP, false)
        visibility.visible.value = false
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val pairing by viewModel.pairingState.collectAsStateWithLifecycle()
            val couple by viewModel.coupleState.collectAsStateWithLifecycle()
            val dark = when (couple?.theme) {
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
                else -> isSystemInDarkTheme()
            }
            // The clock and battery icons follow the app's theme, which may differ from the phone's.
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
            }
            LaunchedEffect(couple?.outside) { if (couple?.outside == true) CompanionService.start(this@MainActivity) }
            LaunchedEffect(Unit) {
                viewModel.notices.collect { Toast.makeText(this@MainActivity, it, Toast.LENGTH_LONG).show() }
            }
            MiniLoveTheme(dark) {
                val state = couple
                if (pairing is PairingState.Paired && state != null) LoveNavHost(state, viewModel) else PairingScreens(pairing, actions)
            }
        }
    }

    private val actions by lazy {
        val pairing = viewModel.pairing
        PairingActions(
            onName = { viewModel.run { pairing.setName(it) } },
            onInvite = { viewModel.run { pairing.createInvite() } },
            onCancelInvite = { viewModel.run { pairing.cancelInvite() } },
            onConfirm = { viewModel.run { pairing.confirmPartner() } },
            onJoin = { viewModel.run { pairing.join(it) } },
            onCancelJoining = { viewModel.run { pairing.cancelJoining() } },
            onEndOld = { viewModel.endPairing() },
            onLeaveEnded = { viewModel.leaveEndedCouple() },
        )
    }
}
