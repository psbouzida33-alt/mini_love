package app.minilove.android.feature.pet

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Favourites = listOf(
    "com.whatsapp", "com.instagram.android", "com.zhiliaoapp.musically", "com.facebook.katana", "com.facebook.orca",
    "com.google.android.youtube", "com.snapchat.android", "org.telegram.messenger", "com.spotify.music",
    "com.android.chrome", "com.google.android.apps.maps", "com.netflix.mediaclient",
)

/** Gives the characters this phone's app icons to ride, juggle and carry. Nothing about them is stored or sent. */
suspend fun PetWorld.loadApps(context: Context) {
    val (found, titles) = withContext(Dispatchers.Default) {
        val manager = context.packageManager
        val launchable = manager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        val favourites = Favourites.mapNotNull { name -> launchable.find { it.activityInfo.packageName == name } }
        val others = launchable.shuffled().filter { it !in favourites && it.activityInfo.packageName != context.packageName }
        val icons = mutableListOf<Bitmap>()
        val names = mutableListOf<String>()
        for (app in (favourites + others).take(maxOf(14, favourites.size))) {
            runCatching {
                val drawable = app.loadIcon(manager)
                val bitmap = createBitmap(144, 144)
                drawable.setBounds(0, 0, 144, 144)
                drawable.draw(Canvas(bitmap))
                val label = app.loadLabel(manager).toString()
                icons += bitmap
                names += if (label.length > 12) label.take(11) + "." else label
            }
        }
        icons.toList() to names.toList()
    }
    icons = found
    names = titles
}
