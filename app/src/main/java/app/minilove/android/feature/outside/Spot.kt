package app.minilove.android.feature.outside

import android.content.Context
import androidx.core.content.edit

/** A chosen place, as a share of the world from 0 to 1, so that it survives turning the phone. */
data class Spot(val x: Float, val y: Float)

/** Remembers where each character was put, on this phone only. */
class SpotMemory(context: Context, private val who: String) {
    private val saved = context.getSharedPreferences("spots", Context.MODE_PRIVATE)

    fun load(): Spot? = if (saved.contains("$who-x")) Spot(saved.getFloat("$who-x", 0f), saved.getFloat("$who-y", 1f)) else null

    fun save(x: Float, y: Float) = saved.edit {
        putFloat("$who-x", x.coerceIn(0f, 1f))
        putFloat("$who-y", y.coerceIn(0f, 1f))
    }

    fun clear() = saved.edit {
        remove("$who-x")
        remove("$who-y")
    }
}
