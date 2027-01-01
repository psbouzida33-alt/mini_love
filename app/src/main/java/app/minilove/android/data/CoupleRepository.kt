package app.minilove.android.data

import android.net.Uri
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.LocalMedia
import java.io.File
import kotlinx.coroutines.flow.StateFlow

/** What the screens need. Step 5 replaces the local test version with the encrypted one. */
interface CoupleRepository {
    /** Null until the saved state has loaded. */
    val state: StateFlow<CoupleState?>

    fun update(change: (CoupleState) -> CoupleState)
    fun sendText(text: String)
    suspend fun sendMedia(uris: List<Uri>): Boolean
    fun deleteForBoth(messageId: String)
    fun markAllSeen()
    fun nudge()
    fun saveToMemories(messageId: String)
    suspend fun addMemories(uris: List<Uri>): Boolean
    fun removeMemory(memoryId: String)
    fun receiveTestMessage()
    fun file(name: String): File
    fun find(mediaFile: String): LocalMedia?
}
