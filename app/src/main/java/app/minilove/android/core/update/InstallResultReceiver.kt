package app.minilove.android.core.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Opens Android's own "Update this app?" question and hears how the installation ended. */
@AndroidEntryPoint
class InstallResultReceiver : BroadcastReceiver() {
    @Inject lateinit var updates: UpdateManager

    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val question = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (question == null) {
                    updates.onInstallStopped(UpdateProblem.FAILED)
                } else {
                    context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // Android restarts the app with the new version.
            else -> updates.onInstallStopped(
                installProblem(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)),
            )
        }
    }
}

/** Android reports a refusal by Play Protect with the same status as the person tapping Cancel. Only the text differs. */
internal fun installProblem(status: Int, message: String?): UpdateProblem? = when {
    status == PackageInstaller.STATUS_FAILURE_BLOCKED -> UpdateProblem.BLOCKED
    message.orEmpty().contains("VERIFICATION", ignoreCase = true) -> UpdateProblem.BLOCKED
    status == PackageInstaller.STATUS_FAILURE_ABORTED -> null
    else -> UpdateProblem.FAILED
}
