package app.minilove.android.core.ui

import android.net.ConnectivityManager
import android.net.Network
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService

/** Whether the phone has a network. Assumes yes until Android says otherwise. */
@Composable
fun rememberOnline(): State<Boolean> {
    val context = LocalContext.current
    return produceState(true) {
        val manager = context.getSystemService<ConnectivityManager>() ?: return@produceState
        value = manager.activeNetwork != null
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { value = true }
            override fun onLost(network: Network) { value = false }
        }
        manager.registerDefaultNetworkCallback(callback)
        awaitDispose { manager.unregisterNetworkCallback(callback) }
    }
}
