package app.minilove.android.feature.outside

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.minilove.android.core.ui.components.PhotoLoader
import app.minilove.android.core.ui.theme.MiniLoveTheme
import app.minilove.android.feature.pet.Character
import app.minilove.android.feature.pet.PetActivity
import app.minilove.android.feature.pet.PetColors
import app.minilove.android.feature.pet.PetHeight
import app.minilove.android.feature.pet.PetLook
import app.minilove.android.feature.pet.PetWidth
import app.minilove.android.feature.pet.SpeechBubble
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lets Compose run in a window that belongs to a service instead of an activity. */
internal class WindowOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = saved.savedStateRegistry

    init {
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun close() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/** One partner standing on top of whatever the phone is showing. */
@SuppressLint("ClickableViewAccessibility", "RtlHardcoded") // Positions are screen pixels. Home offers the same actions accessibly.
internal class OutsideCharacter(
    private val context: Context,
    private val scope: CoroutineScope,
    private val owner: WindowOwner,
    private val colors: PetColors,
    private val load: PhotoLoader,
    private val home: Float,
    /** Returns true if the tap was used for something, such as opening a new message. */
    private val onTap: () -> Boolean,
) {
    private val windows = context.getSystemService(WindowManager::class.java)
    // Read each time, because the display size setting and foldables change them.
    private val density get() = context.resources.displayMetrics.density
    private val width get() = (PetWidth.value * density).toInt()
    private val height get() = (PetHeight.value * density).toInt()
    private val bubbleWidth get() = (196 * density).toInt()

    var look by mutableStateOf<PetLook?>(null)
    private var activity by mutableStateOf(PetActivity.REST)
    private var line by mutableStateOf<String?>(null)
    /** Something important that stays in the bubble until it is dealt with. */
    private var notice: String? = null

    private val position = Animatable(Offset.Zero, Offset.VectorConverter)
    private var body: View? = null
    private var bubble: View? = null
    private var life: Job? = null
    private var motion: Job? = null

    private fun window(w: Int, h: Int, extraFlags: Int) = LayoutParams(
        w, h, LayoutParams.TYPE_APPLICATION_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            LayoutParams.FLAG_LAYOUT_NO_LIMITS or extraFlags,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.LEFT }

    private val bodyPlace = window(width, height, 0)
    // Touches go through the bubble. Android allows that only for windows that are slightly see-through.
    private val bubblePlace = window(bubbleWidth, (76 * density).toInt(), LayoutParams.FLAG_NOT_TOUCHABLE).apply { alpha = 0.8f }

    /** The whole screen, without the navigation bar they stand on. */
    private fun screen(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= 30) {
            val metrics = windows.maximumWindowMetrics
            val bar = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
            return metrics.bounds.width() - bar.left - bar.right to metrics.bounds.height() - bar.bottom
        }
        val size = Point().also { @Suppress("DEPRECATION") windows.defaultDisplay.getRealSize(it) }
        val visible = context.resources.displayMetrics
        // What is missing at the bottom is the navigation bar. Notches at the top are part of the difference too.
        return visible.widthPixels to (if (size.x == visible.widthPixels) minOf(size.y, visible.heightPixels + statusBar()) else size.y)
    }

    @SuppressLint("InternalInsetResource", "DiscouragedApi") // The only way before Android 11.
    private fun statusBar() = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        .let { if (it == 0) 0 else context.resources.getDimensionPixelSize(it) }

    private fun floor() = (screen().second - height).toFloat()

    private fun view(content: @Composable () -> Unit) = ComposeView(context).apply {
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setContent { MiniLoveTheme { content() } }
    }

    fun show() {
        if (body != null) return
        scope.launch {
            if (position.value == Offset.Zero) position.snapTo(Offset((screen().first - width) * home, floor()))
            keepOnScreen()
            place()
        }
        val figure = view { look?.let { Character(activity, colors, it.face, load, it.name) } }
        figure.setOnTouchListener(Touch())
        val speech = view { Box(Modifier.fillMaxSize(), Alignment.BottomCenter) { line?.let { SpeechBubble(it) } } }
        windows.addView(figure, bodyPlace)
        windows.addView(speech, bubblePlace)
        body = figure
        bubble = speech
        life = scope.launch { live() }
    }

    fun hide() {
        life?.cancel()
        motion?.cancel()
        listOfNotNull(body, bubble).forEach(windows::removeViewImmediate)
        body = null
        bubble = null
        activity = PetActivity.REST
        line = notice
    }

    /** Says something now. With [keep] it stays until [clearNotice]. */
    fun say(text: String, keep: Boolean = false, doing: PetActivity = PetActivity.PARTY) {
        if (keep) notice = text
        line = text
        if (body == null) return
        life?.cancel()
        activity = doing
        life = scope.launch {
            delay(5000)
            activity = PetActivity.REST
            live()
        }
    }

    fun clearNotice() {
        if (notice == null) return
        notice = null
        line = null
    }

    fun onScreenChanged() {
        if (body != null) scope.launch {
            keepOnScreen()
            place()
        }
    }

    private suspend fun keepOnScreen() {
        val x = position.value.x.coerceIn(0f, (screen().first - width).coerceAtLeast(0).toFloat())
        position.snapTo(Offset(x, floor()))
    }

    private fun place() {
        val (x, y) = position.value
        bodyPlace.width = width
        bodyPlace.height = height
        bubblePlace.width = bubbleWidth
        bubblePlace.height = (76 * density).toInt()
        bodyPlace.x = x.toInt()
        bodyPlace.y = y.toInt()
        // Near the edge the bubble moves inwards rather than being cut off.
        bubblePlace.x = (x.toInt() + width / 2 - bubbleWidth / 2).coerceIn(0, (screen().first - bubbleWidth).coerceAtLeast(0))
        bubblePlace.y = y.toInt() - bubblePlace.height
        body?.let { windows.updateViewLayout(it, bodyPlace) }
        bubble?.let { windows.updateViewLayout(it, bubblePlace) }
    }

    private suspend fun live() {
        while (true) {
            line = notice
            activity = PetActivity.REST
            delay(Random.nextLong(6_000, 15_000)) // Mostly quiet, out of the way and easy on the battery.
            perform(PetActivity.next(PetActivity.REST, LocalTime.now().hour, Random::nextInt))
        }
    }

    private suspend fun perform(next: PetActivity) {
        activity = next
        line = notice ?: next.lines[Random.nextInt(next.lines.size)]
        if (next == PetActivity.WALK) {
            // Each strolls in their own half, so they do not hide each other.
            val half = screen().first / 2f
            val target = (if (home < 0.5f) 0f else half) + Random.nextFloat() * (half - width).coerceAtLeast(0f)
            val time = (abs(target - position.value.x) / density * 14).toInt().coerceIn(600, 7000)
            position.animateTo(Offset(target, floor()), tween(time, easing = LinearEasing)) { place() }
        } else {
            delay(3500)
            line = notice
            delay(2500)
        }
    }

    private inner class Touch : View.OnTouchListener {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var start = Offset.Zero
        private var origin = Offset.Zero
        private var dragging = false
        private var speed: VelocityTracker? = null

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val finger = Offset(event.rawX, event.rawY)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    start = finger
                    origin = position.value
                    dragging = false
                    speed = VelocityTracker.obtain()
                }
                MotionEvent.ACTION_MOVE -> {
                    val moved = finger - start
                    if (!dragging && hypot(moved.x, moved.y) > slop) {
                        dragging = true
                        life?.cancel()
                        motion?.cancel()
                        activity = PetActivity.HELD
                        line = PetActivity.HELD.lines.random()
                    }
                    if (dragging) scope.launch {
                        position.snapTo(origin + moved)
                        place()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        speed?.computeCurrentVelocity(1000)
                        drop(speed?.xVelocity ?: 0f)
                    } else if (event.actionMasked == MotionEvent.ACTION_UP && !onTap()) {
                        life?.cancel()
                        life = scope.launch {
                            perform(PetActivity.next(activity, LocalTime.now().hour, Random::nextInt))
                            live()
                        }
                    }
                    speed?.recycle()
                    speed = null
                }
            }
            // The window itself moves, so the tracker needs the finger's place on the screen.
            speed?.let { tracker ->
                val copy = MotionEvent.obtain(event).apply { setLocation(event.rawX, event.rawY) }
                tracker.addMovement(copy)
                copy.recycle()
            }
            return true
        }

        /** Falls to the bottom with a bounce, and slides in the direction of the throw. */
        private fun drop(sideways: Float) {
            activity = PetActivity.REST
            line = notice
            val x = (position.value.x + sideways * 0.25f).coerceIn(0f, (screen().first - width).coerceAtLeast(0).toFloat())
            motion = scope.launch {
                position.animateTo(Offset(x, floor()), spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) { place() }
            }
            life = scope.launch { live() }
        }
    }
}
