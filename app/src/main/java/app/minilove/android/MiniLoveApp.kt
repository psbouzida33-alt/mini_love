package app.minilove.android

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import kotlin.concurrent.thread

@HiltAndroidApp
class MiniLoveApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Version 0.3 kept its trial messages unencrypted. Remove them.
        thread {
            File(filesDir, "test-state.json").delete()
            File(filesDir, "test-media").deleteRecursively()
        }
    }
}
