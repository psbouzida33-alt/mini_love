package app.minilove.android.core.update

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class UpdateInfoTest {
    private val prefix = "https://github.com/me/app/releases/download/"
    private val file = ByteArray(200_000) { it.toByte() }
    private val hash = MessageDigest.getInstance("SHA-256").digest(file).joinToString("") { "%02x".format(it) }
    private val info = UpdateInfo(3, "0.3.0", "${prefix}v0.3.0/app.apk", hash, file.size.toLong())

    private fun parse(version: Long = 3, url: String = info.url, sha: String = hash, size: Long = info.sizeBytes) =
        parseUpdate(
            """{"versionCode":$version,"versionName":"0.3.0","url":"$url","sha256":"$sha","sizeBytes":$size,"new":1}""",
            currentVersion = 2,
            allowedUrlPrefix = prefix,
        )

    @Test
    fun offersANewerVersion() = assertEquals(info, parse())

    @Test
    fun ignoresTheSameOrAnOlderVersion() {
        assertNull(parse(version = 2))
        assertNull(parse(version = 1))
    }

    @Test
    fun ignoresFilesFromElsewhere() {
        assertNull(parse(url = "https://example.com/app.apk"))
        assertNull(parse(url = "http://github.com/me/app/releases/download/app.apk"))
        assertNull(parse(url = "$prefix../../../../other/app.apk"))
    }

    @Test
    fun ignoresBrokenDescriptions() {
        assertNull(parse(sha = "abc"))
        assertNull(parse(size = 0))
        assertNull(parse(size = 1L shl 40))
        assertNull(parseUpdate("<html>Not found</html>", 2, prefix))
    }

    @Test
    fun copiesAnIntactFileAndReportsProgress() {
        val output = ByteArrayOutputStream()
        var last = 0f
        copyVerified(file.inputStream(), output, info) { last = it }
        assertArrayEquals(file, output.toByteArray())
        assertEquals(1f, last)
    }

    @Test
    fun refusesAChangedShortOrLongFile() {
        val changed = file.copyOf().also { it[5] = 99 }
        for (bad in listOf(changed, file.copyOf(1000), file + 1)) {
            assertThrows(IOException::class.java) {
                copyVerified(bad.inputStream(), ByteArrayOutputStream(), info) {}
            }
        }
    }
}
