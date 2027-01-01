package app.minilove.android.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock
import app.minilove.android.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

enum class UpdateProblem { FAILED, BLOCKED }

sealed interface UpdateState {
    data object None : UpdateState
    data class Available(val info: UpdateInfo, val problem: UpdateProblem? = null) : UpdateState
    data class NeedsPermission(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class Installing(val info: UpdateInfo) : UpdateState
}

/**
 * Finds new versions on GitHub Releases and installs them. Android itself refuses an update
 * that is not signed with the same key as the installed app, and always asks the user first.
 */
@Singleton
class UpdateManager @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.None)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val folder = File(context.cacheDir, "updates")
    private var lastCheck: Long? = null

    /** Checks when the app opens, then at most every six hours. */
    suspend fun checkIfDue() {
        val now = SystemClock.elapsedRealtime()
        if (_state.value != UpdateState.None || lastCheck?.let { now - it < CHECK_INTERVAL_MS } == true) return
        val text = withContext(Dispatchers.IO) {
            folder.deleteRecursively()
            runCatching { open("$RELEASES/latest/download/update.json").use { it.readLimited() } }.getOrNull()
        } ?: return // Offline, or nothing published yet. The next time the app opens tries again.
        lastCheck = now
        parseUpdate(text, BuildConfig.VERSION_CODE.toLong(), "$RELEASES/download/")?.let {
            _state.value = UpdateState.Available(it)
        }
    }

    suspend fun start() {
        val info = when (val current = _state.value) {
            is UpdateState.Available -> current.info
            is UpdateState.NeedsPermission -> current.info
            else -> return
        }
        if (!canInstall()) {
            _state.value = UpdateState.NeedsPermission(info)
            return
        }
        _state.value = UpdateState.Downloading(info, 0f)
        try {
            withContext(Dispatchers.IO) {
                val file = download(info)
                _state.value = UpdateState.Installing(info)
                install(file)
                file.delete()
            }
        } catch (e: CancellationException) {
            _state.value = UpdateState.Available(info)
            throw e
        } catch (_: Exception) {
            _state.value = UpdateState.Available(info, UpdateProblem.FAILED)
        }
    }

    fun canInstall() = context.packageManager.canRequestPackageInstalls()

    internal fun onInstallStopped(problem: UpdateProblem?) {
        (_state.value as? UpdateState.Installing)?.let { _state.value = UpdateState.Available(it.info, problem) }
    }

    private suspend fun download(info: UpdateInfo): File = withContext(Dispatchers.IO) {
        folder.mkdirs()
        val file = File(folder, "update.apk")
        open(info.url).use { input ->
            file.outputStream().use { output ->
                copyVerified(input, output, info) { progress ->
                    ensureActive()
                    _state.value = UpdateState.Downloading(info, progress)
                }
            }
        }
        file
    }

    private fun install(file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("update.apk", 0, file.length()).use { output ->
                file.inputStream().use { it.copyTo(output) }
                session.fsync(output)
            }
            // The system adds the result to this intent, so it has to be mutable. Its target is fixed.
            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val result = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallResultReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable,
            )
            session.commit(result.intentSender)
        }
    }

    private fun open(address: String) = (URL(address).openConnection() as HttpURLConnection).run {
        connectTimeout = 15_000
        readTimeout = 30_000
        if (responseCode != HttpURLConnection.HTTP_OK) {
            disconnect()
            throw IOException("Server answered $responseCode")
        }
        inputStream
    }

    private fun java.io.InputStream.readLimited(): String {
        val buffer = ByteArray(16 * 1024)
        var size = 0
        while (size < buffer.size) {
            val read = read(buffer, size, buffer.size - size)
            if (read < 0) break
            size += read
        }
        return String(buffer, 0, size)
    }

    private companion object {
        const val RELEASES = "https://github.com/psbouzida33-alt/mini_love/releases"
        const val CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000
    }
}
