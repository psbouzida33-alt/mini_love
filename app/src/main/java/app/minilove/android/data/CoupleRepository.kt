package app.minilove.android.data

import android.net.Uri
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.Mood
import app.minilove.android.core.model.SeenSymbol
import app.minilove.android.core.model.ThemeChoice
import kotlinx.coroutines.flow.StateFlow

/** Everything a paired couple shares. Screens read [state]; every change reaches the partner by itself. */
interface CoupleRepository {
    /** Null until a couple exists and its saved state has loaded. */
    val state: StateFlow<CoupleState?>

    /** True while the app is on screen. Messages travel only then. */
    fun setActive(active: Boolean)

    fun sendText(text: String)
    suspend fun sendPhotos(uris: List<Uri>): Boolean
    fun retry(messageId: String)
    fun deleteForBoth(messageId: String)
    fun markAllSeen()
    suspend fun nudge(): Boolean

    fun saveToMemories(messageId: String)
    suspend fun addMemories(uris: List<Uri>): Boolean
    fun removeMemory(memoryId: String)
    suspend fun photo(file: String): ByteArray?

    fun setName(name: String)
    suspend fun setPicture(uri: Uri?): Boolean
    fun setMood(mood: Mood?)
    fun setStartDay(epochDay: Long?)
    fun setSeenSymbol(symbol: SeenSymbol)
    fun setTheme(theme: ThemeChoice)
    fun setShowPet(show: Boolean)
}
