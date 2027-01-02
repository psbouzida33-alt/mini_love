package app.minilove.android.feature.outside

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import app.minilove.android.R

/** Returns a function that sends the characters outside or calls them back, asking for what Android requires. */
@Composable
fun rememberOutsideSwitch(onChange: (Boolean) -> Unit, onNotice: (Int) -> Unit): (Boolean) -> Unit {
    val context = LocalContext.current
    // They go out whatever the answer is. Without it only the message notification is missing.
    val notifications = rememberLauncherForActivityResult(RequestPermission()) { onChange(true) }
    fun goOut() {
        if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS) else onChange(true)
    }
    val overlay = rememberLauncherForActivityResult(StartActivityForResult()) {
        if (Settings.canDrawOverlays(context)) goOut() else onNotice(R.string.outside_denied)
    }
    return { outside ->
        when {
            !outside -> onChange(false)
            Settings.canDrawOverlays(context) -> goOut()
            else -> {
                // Newer Android versions open a list of all apps instead of this app's own switch.
                if (Build.VERSION.SDK_INT >= 30) onNotice(R.string.outside_find)
                overlay.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri()))
            }
        }
    }
}
