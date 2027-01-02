package app.minilove.android.feature.outside

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.graphics.Point
import android.os.Build
import android.provider.Settings
import android.view.Choreographer
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.minilove.android.MainActivity
import app.minilove.android.R
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.Photo
import app.minilove.android.data.ActiveReason
import app.minilove.android.data.CoupleRepository
import app.minilove.android.feature.pet.Pet
import app.minilove.android.feature.pet.PetWorld
import app.minilove.android.feature.pet.loadApps
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Keeps both characters on the screen and the chat connected, so a new message is announced at once. */
@AndroidEntryPoint
class CompanionService : Service() {
    @Inject lateinit var couple: CoupleRepository
    @Inject lateinit var app: AppVisibility

    private val scope = CoroutineScope(SupervisorJob() + AndroidUiDispatcher.Main)
    private val screenOn = MutableStateFlow(true)
    private val world = PetWorld(400f, 700f)
    private lateinit var me: PetWindow
    private lateinit var partner: PetWindow
    private var running = false
    private var lastFrame = 0L
    private var meeting = 6f
    private var started = false

    private val screenWatcher = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            screenOn.value = intent.action == Intent.ACTION_SCREEN_ON
        }
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, ONGOING, ongoing(), type)
        if (intent?.action == ACTION_HIDE) couple.setOutside(false)
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!started) start()
        return START_STICKY
    }

    private fun start() {
        started = true
        couple.setActive(ActiveReason.COMPANIONS, true)
        ContextCompat.registerReceiver(
            this, screenWatcher,
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        measure()
        me = PetWindow(this, Pet('c', world), SpotMemory(this, "me")) { false }
        partner = PetWindow(this, Pet('a', world), SpotMemory(this, "partner")) {
            val unread = (couple.state.value?.unread ?: 0) > 0
            if (unread) startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            unread
        }
        listOf(me, partner).forEachIndexed { i, window ->
            // They drop in from above and wave, unless they have a place of their own.
            window.pet.x = world.width * (0.14f + 0.5f * i)
            window.pet.y = 170 * world.scale
            window.pet.next = "wave"
            window.restore()
        }
        scope.launch { world.loadApps(this@CompanionService) }
        scope.launch {
            combine(app.visible, screenOn) { appOpen, on -> on && !appOpen }.distinctUntilChanged().collectLatest { outside ->
                if (outside) {
                    me.sync()
                    partner.sync()
                    me.show()
                    partner.show()
                    resume()
                } else {
                    pause()
                    me.hide()
                    partner.hide()
                }
            }
        }
        scope.launch {
            var last: CoupleState? = null
            couple.state.collectLatest { now ->
                if (now == null) {
                    delay(5000) // Loading takes a moment. Longer means the pairing has ended.
                    stopSelf()
                } else {
                    if (!now.outside) stopSelf()
                    update(last, now)
                    last = now
                }
            }
        }
    }

    private fun update(before: CoupleState?, now: CoupleState) {
        world.scale = now.petSize.scale
        if (before == null || before.myPicture != now.myPicture) wear(me, now.myPicture)
        if (before == null || before.partnerPicture != now.partnerPicture) wear(partner, now.partnerPicture)
        val notices = getSystemService(NotificationManager::class.java)
        if (now.unread == 0) {
            partner.pet.notice = null
            notices.cancel(MESSAGE)
        } else if (before == null || now.unread > before.unread) {
            partner.pet.notice = getString(R.string.pet_message)
            partner.pet.perform("party")
            if (!app.visible.value) notices.notify(MESSAGE, message())
        }
        if (before != null && now.partnerNudgeAt != null && now.partnerNudgeAt > (before.partnerNudgeAt ?: 0)) {
            partner.pet.perform("wave")
            partner.pet.announce(getString(R.string.pet_nudge, now.partnerName), 8f)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!started) return
        measure()
        listOf(me, partner).forEach {
            it.restore()
            it.pet.x = it.pet.x.coerceAtMost(world.width - 40)
        }
    }

    private fun wear(window: PetWindow, face: Photo?) {
        scope.launch {
            window.head = face?.let { couple.photo(it.file) }?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        }
    }

    /** The size of the whole screen in dp, without the navigation bar they stand on. */
    @SuppressLint("InternalInsetResource", "DiscouragedApi") // The only way before Android 11.
    private fun measure() {
        val windows = getSystemService(WindowManager::class.java)
        val density = resources.displayMetrics.density
        val (width, height) = if (Build.VERSION.SDK_INT >= 30) {
            val metrics = windows.maximumWindowMetrics
            val bar = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
            metrics.bounds.width() - bar.left - bar.right to metrics.bounds.height() - bar.bottom
        } else {
            val size = Point().also { @Suppress("DEPRECATION") windows.defaultDisplay.getRealSize(it) }
            val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
            val bar = if (id > 0) resources.getDimensionPixelSize(id) else 0
            size.x to size.y - if (size.x > size.y) min(bar, (24 * density).toInt()) else bar
        }
        world.width = width / density
        world.floor = height / density
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(now: Long) {
            if (!running) return
            Choreographer.getInstance().postFrameCallback(this)
            if (lastFrame != 0L && now - lastFrame < 15_000_000) return
            val dt = if (lastFrame == 0L) 0.016f else min(0.034f, (now - lastFrame) / 1e9f)
            lastFrame = now
            for (window in listOf(me, partner)) {
                window.pet.step(dt)
                window.refresh()
            }
            meeting -= dt
            if (meeting <= 0) meeting = if (Pet.meet(me.pet, partner.pet)) 25f else 1f
        }
    }

    private fun resume() {
        if (running) return
        running = true
        lastFrame = 0L
        Choreographer.getInstance().postFrameCallback(frame)
    }

    private fun pause() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frame)
    }

    override fun onDestroy() {
        if (started) {
            unregisterReceiver(screenWatcher)
            pause()
            me.hide()
            partner.hide()
            couple.setActive(ActiveReason.COMPANIONS, false)
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun openApp() = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    private fun channel(id: String, name: Int, importance: Int) =
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(id, getString(name), importance))

    private fun ongoing(): Notification {
        channel("outside", R.string.channel_outside, NotificationManager.IMPORTANCE_MIN)
        val hide = PendingIntent.getService(
            this, 1, Intent(this, CompanionService::class.java).setAction(ACTION_HIDE), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, "outside")
            .setSmallIcon(R.drawable.ic_favorite_filled)
            .setContentTitle(getString(R.string.outside_notification))
            .setContentIntent(openApp())
            .addAction(0, getString(R.string.outside_hide), hide)
            .setOngoing(true)
            .build()
    }

    /** Says only that there is a message, never what it is or from whom. */
    private fun message(): Notification {
        channel("messages", R.string.channel_messages, NotificationManager.IMPORTANCE_HIGH)
        return NotificationCompat.Builder(this, "messages")
            .setSmallIcon(R.drawable.ic_favorite_filled)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.new_message))
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
    }

    companion object {
        private const val ACTION_HIDE = "hide"
        private const val ONGOING = 1
        private const val MESSAGE = 2

        /** Only while the app is open: Android does not allow starting it from the background. */
        fun start(context: Context) {
            if (Settings.canDrawOverlays(context)) ContextCompat.startForegroundService(context, Intent(context, CompanionService::class.java))
        }
    }
}
