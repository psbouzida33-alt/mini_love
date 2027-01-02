package app.minilove.android.feature.outside

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import app.minilove.android.feature.pet.Pet
import app.minilove.android.feature.pet.PetGrab
import app.minilove.android.feature.pet.PetPainter
import app.minilove.android.feature.pet.Release
import kotlin.math.roundToInt

/** One character standing on top of whatever the phone is showing, in a window that moves with it. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility", "RtlHardcoded") // Screen positions. Home offers the same.
internal class PetWindow(
    context: Context,
    val pet: Pet,
    private val memory: SpotMemory,
    /** Returns true if the tap was used for something, such as opening a new message. */
    private val onTap: () -> Boolean,
) : View(context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val density get() = resources.displayMetrics.density
    private val painter = PetPainter()
    private val grab = PetGrab(pet)
    var head: Bitmap? = null

    private val place = LayoutParams(
        0, 0, LayoutParams.TYPE_APPLICATION_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            LayoutParams.FLAG_LAYOUT_NO_LIMITS or LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.LEFT }

    var shown = false
        private set

    /** Moves the window under the character. Returns true if anything changed. */
    private fun follow(): Boolean {
        val world = pet.world
        val scale = world.scale
        val width = (150 * scale * density).toInt()
        val height = (208 * scale * density).toInt()
        // Lying down it is wider to one side, so it is kept fully on screen.
        val centre = if (pet.isIn("sleep")) pet.x.coerceIn(75 * scale, (world.width - 75 * scale).coerceAtLeast(75 * scale)) else pet.x
        val x = ((centre - 75 * scale) * density).roundToInt()
        val y = ((pet.y - 200 * scale) * density).roundToInt()
        if (x == place.x && y == place.y && width == place.width && height == place.height) return false
        place.x = x
        place.y = y
        place.width = width
        place.height = height
        return true
    }

    fun show() {
        if (shown) return
        follow()
        windows.addView(this, place)
        shown = true
    }

    fun hide() {
        if (!shown) return
        windows.removeViewImmediate(this)
        shown = false
    }

    fun refresh() {
        if (!shown) return
        if (follow()) windows.updateViewLayout(this, place)
        invalidate()
    }

    /** Puts the character back where it was left, for example after the phone was turned. */
    fun restore() {
        val spot = memory.load() ?: return
        pet.x = spot.x * pet.world.width
        pet.y = spot.y * pet.world.floor
        pet.anchored = true
        pet.state = if (pet.inAir()) "sit" else "idle"
        pet.seated = pet.inAir()
        pet.world.remember(pet.x, pet.y)
    }

    /** Lets go of a place that "Ensa blayes" has cleared. */
    fun sync() {
        if (pet.anchored && memory.load() == null) {
            pet.world.spots.clear()
            pet.release()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val unit = density * pet.world.scale
        canvas.scale(unit, unit)
        canvas.translate(75f, 200f)
        painter.draw(canvas, pet, head)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.rawX / density
        val y = event.rawY / density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> grab.down(x, y, event.eventTime)
            MotionEvent.ACTION_MOVE -> grab.move(x, y, event.eventTime)
            MotionEvent.ACTION_CANCEL -> grab.cancel()
            MotionEvent.ACTION_UP -> when (grab.up(event.eventTime)) {
                Release.TAP -> if (!onTap()) pet.perform(pet.anyAct())
                Release.PLACED -> memory.save(pet.x / pet.world.width, pet.y / pet.world.floor)
                Release.THROWN -> memory.clear()
                Release.NOTHING -> Unit
            }
        }
        return true
    }
}
