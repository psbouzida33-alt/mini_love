package app.minilove.android.feature.pairing

import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import app.minilove.android.R
import app.minilove.android.core.ui.components.LineField
import app.minilove.android.core.ui.components.PrimaryButton
import app.minilove.android.core.ui.components.SecondaryButton
import app.minilove.android.data.PairingProblem
import app.minilove.android.data.PairingState
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val MAX_NAME = 30

/** What the person can do before a couple exists. */
class PairingActions(
    val onName: (String) -> Unit = {},
    val onInvite: () -> Unit = {},
    val onCancelInvite: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onJoin: (String) -> Unit = {},
    val onCancelJoining: () -> Unit = {},
    val onEndOld: () -> Unit = {},
    val onLeaveEnded: () -> Unit = {},
)

@Composable
fun PairingScreens(state: PairingState, actions: PairingActions) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (state) {
            PairingState.SignedOut -> SignIn()
            PairingState.NeedsName -> Name(actions.onName)
            is PairingState.Unpaired -> Unpaired(state, actions)
            is PairingState.Inviting -> Inviting(state, actions.onCancelInvite)
            is PairingState.ConfirmPartner -> Page(stringResource(R.string.pair_confirm_title, state.name), R.string.pair_confirm_body, state.problem) {
                PrimaryButton(stringResource(R.string.pair_confirm_yes), actions.onConfirm, enabled = !state.busy)
                SecondaryButton(stringResource(R.string.pair_confirm_no), actions.onCancelInvite, enabled = !state.busy)
            }
            PairingState.WaitingForInviter -> Page(stringResource(R.string.pair_waiting_title), R.string.pair_waiting_body) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                SecondaryButton(stringResource(R.string.cancel), actions.onCancelJoining)
            }
            is PairingState.KeyMissing -> Page(stringResource(R.string.pair_key_title), R.string.pair_key_body, state.problem) {
                PrimaryButton(stringResource(R.string.pair_key_end), actions.onEndOld)
            }
            PairingState.Ended -> Page(stringResource(R.string.pair_ended_title), R.string.pair_ended_body) {
                PrimaryButton(stringResource(R.string.pair_ended_again), actions.onLeaveEnded)
            }
            PairingState.Loading, is PairingState.Paired -> Unit
        }
    }
}

private val PairingProblem.text: Int
    get() = when (this) {
        PairingProblem.OFFLINE -> R.string.problem_offline
        PairingProblem.NOT_AN_INVITE -> R.string.problem_not_invite
        PairingProblem.OWN_INVITE -> R.string.problem_own_invite
        PairingProblem.INVITE_GONE -> R.string.problem_invite_gone
        PairingProblem.REFUSED -> R.string.problem_refused
        PairingProblem.UNSAFE -> R.string.problem_unsafe
    }

@Composable
private fun Page(title: String, body: Int, problem: PairingProblem? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).widthIn(max = 480.dp).fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy((-16).dp),
            ) {
                repeat(2) { Box(Modifier.size(72.dp).border(5.dp, MaterialTheme.colorScheme.primary, CircleShape)) }
            }
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (problem != null) {
                Text(stringResource(problem.text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
            }
            content()
        }
    }
}

@Composable
private fun SignIn() {
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<Int?>(null) }
    Page(stringResource(R.string.welcome_title), R.string.welcome_body) {
        problem?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge) }
        PrimaryButton(
            stringResource(R.string.sign_in_google),
            onClick = {
                scope.launch {
                    busy = true
                    problem = activity?.let { signInWithGoogle(it) }
                    busy = false
                }
            },
            enabled = !busy,
        )
        Text(
            stringResource(R.string.sign_in_privacy),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Name(onName: (String) -> Unit) {
    val name = rememberTextFieldState()
    Page(stringResource(R.string.name_title), R.string.name_body) {
        LineField(name, stringResource(R.string.your_name), MAX_NAME, capitalization = KeyboardCapitalization.Words)
        PrimaryButton(stringResource(R.string.next), { onName(name.text.trim().toString()) }, enabled = name.text.isNotBlank())
    }
}

@Composable
private fun Unpaired(state: PairingState.Unpaired, actions: PairingActions) {
    val context = LocalContext.current
    Page(stringResource(R.string.pair_title), R.string.pair_body, state.problem) {
        PrimaryButton(stringResource(R.string.pair_invite), actions.onInvite, enabled = !state.busy)
        SecondaryButton(
            stringResource(R.string.pair_scan),
            onClick = {
                val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
                GmsBarcodeScanning.getClient(context, options).startScan().addOnSuccessListener { actions.onJoin(it.rawValue.orEmpty()) }
            },
            enabled = !state.busy,
        )
        SecondaryButton(
            stringResource(R.string.pair_paste),
            onClick = {
                val clip = context.getSystemService<ClipboardManager>()?.primaryClip
                actions.onJoin(clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty())
            },
            enabled = !state.busy,
        )
    }
}

@Composable
private fun Inviting(state: PairingState.Inviting, onCancel: () -> Unit) {
    val context = LocalContext.current
    val left by produceState(state.expiresAt - System.currentTimeMillis(), state.expiresAt) {
        while (true) {
            value = (state.expiresAt - System.currentTimeMillis()).coerceAtLeast(0)
            delay(1000)
        }
    }
    Page(stringResource(R.string.invite_title), R.string.invite_body) {
        val code = remember(state.link) { qrCode(state.link) }
        // White in dark mode too, so that cameras can read it.
        Box(Modifier.align(Alignment.CenterHorizontally).background(Color.White, MaterialTheme.shapes.medium).padding(16.dp)) {
            Image(code.asImageBitmap(), stringResource(R.string.invite_qr), Modifier.size(220.dp), filterQuality = FilterQuality.None)
        }
        Text(
            stringResource(R.string.invite_expires, "%d:%02d".format(left / 60_000, left / 1000 % 60)),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        val message = stringResource(R.string.invite_message, state.link)
        SecondaryButton(stringResource(R.string.invite_share), onClick = {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
            context.startActivity(Intent.createChooser(send, null))
        })
        Text(
            stringResource(R.string.invite_warning),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onCancel, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.cancel)) }
    }
}

private fun qrCode(text: String): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0)
    return createBitmap(matrix.width, matrix.height).apply {
        for (x in 0 until width) for (y in 0 until height) {
            this[x, y] = if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
}
