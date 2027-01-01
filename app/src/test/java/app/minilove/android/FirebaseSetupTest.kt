package app.minilove.android

import app.minilove.android.core.network.FirebaseModule
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.MemoryCacheSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Skipped when google-services.json is missing, for example in a fresh clone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FirebaseSetupTest {
    @Before
    fun startFirebase() {
        val context = RuntimeEnvironment.getApplication()
        assumeTrue("google-services.json is missing", FirebaseOptions.fromResource(context) != null)
        if (FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context)
    }

    @Test
    fun debugBuildUsesTheDevProject() = assertEquals("mini-love-dev", FirebaseApp.getInstance().options.projectId)

    @Test
    fun firestoreKeepsNothingOnDisk() =
        assertTrue(FirebaseModule.firestore().firestoreSettings.cacheSettings is MemoryCacheSettings)
}
