package app.minilove.android.core.update

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The update.json file attached to each GitHub release. */
@Serializable
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val notes: String = "",
)

private const val MAX_SIZE = 200L * 1024 * 1024
private val json = Json { ignoreUnknownKeys = true }

/** Returns the update only if it is newer and its file comes from [allowedUrlPrefix]. */
internal fun parseUpdate(text: String, currentVersion: Long, allowedUrlPrefix: String): UpdateInfo? {
    val info = runCatching { json.decodeFromString<UpdateInfo>(text) }.getOrNull() ?: return null
    val valid = info.versionCode > currentVersion &&
        info.url.startsWith(allowedUrlPrefix) && ".." !in info.url &&
        info.sha256.matches(Regex("[0-9a-f]{64}")) &&
        info.sizeBytes in 1..MAX_SIZE
    return info.takeIf { valid }
}

/** Copies the file and throws unless its size and SHA-256 are exactly what [info] promised. */
internal fun copyVerified(input: InputStream, output: OutputStream, info: UpdateInfo, onProgress: (Float) -> Unit) {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > info.sizeBytes) throw IOException("Update is larger than expected")
        digest.update(buffer, 0, read)
        output.write(buffer, 0, read)
        onProgress(total.toFloat() / info.sizeBytes)
    }
    val hash = digest.digest().joinToString("") { "%02x".format(it) }
    if (total != info.sizeBytes || hash != info.sha256) throw IOException("Update file is damaged")
}
