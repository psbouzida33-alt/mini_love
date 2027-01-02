package app.minilove.android.feature.outside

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
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.minilove.android.MainActivity
import app.minilove.android.R
import app.minilove.android.core.model.CoupleState
import app.minilove.android.data.ActiveReason
import app.minilove.android.data.CoupleRepository
import app.minilove.android.feature.pet.PetColors
import app.minilove.android.feature.pet.PetLook
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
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
    private val owner by lazy { WindowOwner() }
    private val screenOn = MutableStateFlow(true)
    private lateinit var me: OutsideCharacter
    private lateinit var partner: OutsideCharacter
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
        me = OutsideCharacter(this, scope, owner, PetColors.MINE, couple::photo, home = 0.2f) { false }
        partner = OutsideCharacter(this, scope, owner, PetColors.PARTNER, couple::photo, home = 0.8f) {
            val unread = (couple.state.value?.unread ?: 0) > 0
            if (unread) startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            unread
        }
        scope.launch {
            combine(app.visible, screenOn) { appOpen, on -> on && !appOpen }.distinctUntilChanged().collectLatest { outside ->
                if (outside) {
                    me.show()
                    partner.show()
                } else {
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
        me.look = PetLook(now.myName, now.myPicture)
        partner.look = PetLook(now.partnerName, now.partnerPicture)
        val notices = getSystemService(NotificationManager::class.java)
        if (now.unread == 0) {
            partner.clearNotice()
            notices.cancel(MESSAGE)
        } else if (before == null || now.unread > before.unread) {
            partner.say(getString(R.string.pet_message), keep = true)
            if (!app.visible.value) notices.notify(MESSAGE, message())
        }
        if (before != null && now.partnerNudgeAt != null && now.partnerNudgeAt > (before.partnerNudgeAt ?: 0)) {
            partner.say(getString(R.string.pet_nudge, now.partnerName))
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (started) listOf(me, partner).forEach { it.onScreenChanged() }
    }

    override fun onDestroy() {
        if (started) {
            unregisterReceiver(screenWatcher)
            me.hide()
            partner.hide()
            owner.close()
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
