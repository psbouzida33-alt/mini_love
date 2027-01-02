package app.minilove.android.feature.pet

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.minilove.android.core.model.Photo
import app.minilove.android.core.ui.components.LovePhoto
import app.minilove.android.core.ui.components.PhotoLoader
import app.minilove.android.feature.face.EYE_LINE
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class PetColors(val shirt: Color, val jacket: Color) {
    MINE(Color(0xFFD94F70), Color(0xFF2F2A35)),
    PARTNER(Color(0xFFF2F2F2), Color(0xFF3B5E8C)),
}

internal val PetWidth = 124.dp
internal val PetHeight = 200.dp

// The head's box on the 124 x 200 dp canvas.
private const val HEAD_LEFT = 18f
private const val HEAD_WIDTH = 88f
private const val HEAD_HEIGHT = 109f

private val Skin = Color(0xFFE0AC86)
private val Hair = Color(0xFF2B1D18)
private val Ink = Color(0xFF1B1B1F)
private val Trousers = Color(0xFF3E4A66)
private val Shoes = Color(0xFFE9E9EE)
private val BandRed = Color(0xFFD92B3A)
private val MaskBlue = Color(0xFF3350B8)
private val Blanket = Color(0xFFF2C14E)

/** One person as a sticker: a big head, cut from their own photo if they have one, on a small drawn body. */
@Composable
fun Character(activity: PetActivity, colors: PetColors, face: Photo?, load: PhotoLoader, name: String?, modifier: Modifier = Modifier) {
    // Nothing moves while resting, so the characters cost no battery most of the time.
    val beat by if (LocalInspectionMode.current || activity == PetActivity.REST) {
        remember { mutableFloatStateOf(0.15f) }
    } else {
        rememberInfiniteTransition(label = "pet").animateFloat(
            0f, 1f, infiniteRepeatable(tween(if (activity == PetActivity.SLEEP) 2600 else 900, easing = LinearEasing)), label = "beat",
        )
    }
    val wave = { sin(beat * 2 * PI).toFloat() }
    Box(
        modifier.size(PetWidth, PetHeight).graphicsLayer {
            when (activity) {
                PetActivity.ROPE, PetActivity.PARTY -> translationY = -abs(wave()) * 12.dp.toPx()
                PetActivity.BALL, PetActivity.GUITAR, PetActivity.WALK -> rotationZ = wave() * 4
                PetActivity.HELD -> rotationZ = wave() * 9
                PetActivity.SLEEP -> {
                    rotationZ = -82f
                    translationY = 46.dp.toPx() + wave() * 1.5.dp.toPx()
                }
                else -> translationY = wave() * 1.5.dp.toPx()
            }
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawFigure(activity, colors, wave(), outline = true)
            drawFigure(activity, colors, wave(), outline = false)
            if (activity == PetActivity.LAPTOP) drawLaptop()
            if (activity == PetActivity.SLEEP) {
                drawRoundRect(Color.White, at(27f, 103f), dp(70f, 95f), CornerRadius(16.dp.toPx()))
                drawRoundRect(Blanket, at(30f, 106f), dp(64f, 89f), CornerRadius(14.dp.toPx()))
            }
        }
        val head = Modifier.offset(HEAD_LEFT.dp).size(HEAD_WIDTH.dp, HEAD_HEIGHT.dp)
        if (face != null) {
            LovePhoto(face, load, name, head, ContentScale.Fit)
        } else {
            Canvas(head) { drawFace(asleep = activity == PetActivity.SLEEP) }
        }
        Canvas(head) { drawOutfit(activity.outfit) }
        Canvas(Modifier.fillMaxSize()) {
            if (activity == PetActivity.GYM) drawBarbell(lift = wave())
            if (activity == PetActivity.ROPE) drawRope(colors, wave())
        }
        when (activity) {
            PetActivity.COFFEE -> Prop("☕", 86.dp, 100.dp)
            PetActivity.PIZZA -> Prop("🍕", 84.dp, 98.dp)
            PetActivity.BOOK -> Prop("📖", 47.dp, 124.dp, 26)
            PetActivity.GUITAR -> Prop("🎸", 42.dp, 112.dp, 40)
            PetActivity.SELFIE -> Prop("📱", 99.dp, 70.dp)
            PetActivity.BALL -> Prop("⚽", 92.dp, 166.dp)
            PetActivity.PARTY -> Prop("🎉", 96.dp, 62.dp)
            PetActivity.SLEEP -> Prop("💤", 100.dp, 20.dp)
            else -> Unit
        }
    }
}

@Composable
private fun Prop(text: String, x: Dp, y: Dp, size: Int = 24) = Text(text, fontSize = size.sp, modifier = Modifier.offset(x, y))

private fun DrawScope.at(x: Float, y: Float) = Offset(x.dp.toPx(), y.dp.toPx())
private fun DrawScope.dp(width: Float, height: Float) = Size(width.dp.toPx(), height.dp.toPx())

/** Drawn twice: first everything slightly larger in white, which leaves the sticker edge. */
private fun DrawScope.drawFigure(activity: PetActivity, colors: PetColors, wave: Float, outline: Boolean) {
    val edge = if (outline) 6f else 0f
    fun paint(color: Color) = if (outline) Color.White else color
    fun limb(color: Color, from: Offset, to: Offset, width: Float) = drawLine(paint(color), from, to, (width + edge).dp.toPx(), StrokeCap.Round)

    val moving = activity == PetActivity.BALL || activity == PetActivity.HELD || activity == PetActivity.WALK
    val step = if (moving) wave * 8 else 0f
    limb(Trousers, at(52f, 156f), at(50f - step, 183f), 16f)
    limb(Trousers, at(72f, 156f), at(74f + step, 183f), 16f)
    limb(Shoes, at(49f - step, 191f), at(43f - step, 191f), 10f)
    limb(Shoes, at(75f + step, 191f), at(81f + step, 191f), 10f)

    // Elbow and hand of each arm.
    val arms = when (activity) {
        PetActivity.PARTY, PetActivity.HELD -> listOf(at(24f, 108f), at(10f, 90f), at(100f, 108f), at(114f, 90f))
        PetActivity.WAVE -> listOf(at(22f, 130f), at(36f, 146f), at(102f, 112f), at(111f + wave * 5, 88f))
        PetActivity.SELFIE -> listOf(at(22f, 130f), at(36f, 146f), at(100f, 114f), at(110f, 96f))
        PetActivity.GYM -> listOf(at(28f, 126f), at(18f, 112f - wave * 5), at(96f, 126f), at(106f, 112f - wave * 5))
        PetActivity.LAPTOP, PetActivity.BOOK -> listOf(at(28f, 134f), at(46f, 142f), at(96f, 134f), at(78f, 142f))
        PetActivity.COFFEE, PetActivity.PIZZA -> listOf(at(22f, 130f), at(36f, 146f), at(98f, 136f), at(94f, 122f))
        PetActivity.GUITAR -> listOf(at(26f, 128f), at(42f, 134f), at(98f, 130f), at(84f, 138f))
        PetActivity.ROPE -> listOf(at(30f, 126f), at(18f, 134f), at(94f, 126f), at(106f, 134f))
        PetActivity.BALL, PetActivity.WALK -> listOf(at(28f, 128f), at(26f, 146f), at(96f, 128f), at(98f, 146f))
        else -> listOf(at(20f, 130f), at(38f, 146f), at(104f, 130f), at(86f, 146f)) // Hands on the hips.
    }
    val (leftElbow, left, rightElbow) = arms
    val right = arms[3]
    limb(colors.jacket, at(45f, 114f), leftElbow, 14f)
    limb(colors.jacket, leftElbow, left, 13f)
    limb(colors.jacket, at(79f, 114f), rightElbow, 14f)
    limb(colors.jacket, rightElbow, right, 13f)
    drawCircle(paint(Skin), (6.5f + edge / 2).dp.toPx(), left)
    drawCircle(paint(Skin), (6.5f + edge / 2).dp.toPx(), right)

    val grow = edge / 2
    drawRoundRect(paint(colors.jacket), at(38f - grow, 100f - grow), dp(48f + edge, 60f + edge), CornerRadius(14.dp.toPx()))
    if (!outline) {
        drawRoundRect(colors.shirt, at(52f, 100f), dp(20f, 60f), CornerRadius(4.dp.toPx()))
        // The zip, and the hands again on top of the jacket.
        drawLine(colors.jacket, at(62f, 104f), at(62f, 158f), 1.5.dp.toPx())
        for (hand in listOf(left, right)) drawCircle(Skin, 7.dp.toPx(), hand)
    }
}

private fun DrawScope.drawLaptop() {
    drawRoundRect(Color.White, at(36f, 125f), dp(52f, 36f), CornerRadius(7.dp.toPx()))
    drawRoundRect(Color(0xFFB9BEC9), at(39f, 128f), dp(46f, 30f), CornerRadius(5.dp.toPx()))
    drawCircle(Color.White, 4.dp.toPx(), at(62f, 143f))
}

private fun DrawScope.drawBarbell(lift: Float) {
    val y = 112f - lift * 5
    drawLine(Color(0xFF9AA0AD), at(4f, y), at(120f, y), 4.dp.toPx(), StrokeCap.Round)
    for (x in listOf(3f, 113f)) {
        drawRoundRect(Color.White, at(x - 2, y - 16), dp(12f, 32f), CornerRadius(5.dp.toPx()))
        drawRoundRect(Ink, at(x, y - 14), dp(8f, 28f), CornerRadius(3.dp.toPx()))
    }
    for (x in listOf(18f, 106f)) drawCircle(Skin, 6.5.dp.toPx(), at(x, y))
}

private fun DrawScope.drawRope(colors: PetColors, swing: Float) {
    val reach = 20f + abs(swing) * 52
    drawArc(
        colors.shirt, 0f, if (swing > 0) 180f else -180f, useCenter = false,
        topLeft = at(18f, 134f - reach), size = dp(88f, reach * 2), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
    )
}

/** The face of someone who has not chosen a photo yet. Drawn in the head's box. */
private fun DrawScope.drawFace(asleep: Boolean) {
    val w = size.width
    val h = size.height
    fun oval(color: Color, x: Float, y: Float, width: Float, height: Float) =
        drawOval(color, Offset((x - width / 2) * w, (y - height / 2) * h), Size(width * w, height * h))
    oval(Color.White, 0.5f, 0.5f, 1f, 1f)
    for (side in listOf(0.07f, 0.93f)) oval(Color.White, side, 0.54f, 0.2f, 0.2f)
    oval(Hair, 0.5f, 0.46f, 0.93f, 0.86f)
    for (side in listOf(0.08f, 0.92f)) oval(Skin, side, 0.54f, 0.13f, 0.14f)
    oval(Skin, 0.5f, 0.57f, 0.84f, 0.78f)
    for (x in listOf(0.345f, 0.655f)) {
        if (!asleep) oval(Ink, x, EYE_LINE + 0.03f, 0.1f, 0.085f)
        drawLine(Hair, Offset((x - 0.08f) * w, 0.4f * h), Offset((x + 0.08f) * w, 0.4f * h), 0.04f * w, StrokeCap.Round)
    }
    drawArc(Ink, 20f, 140f, false, Offset(0.36f * w, 0.62f * h), Size(0.28f * w, 0.15f * h), style = Stroke(0.035f * w, cap = StrokeCap.Round))
}

private fun DrawScope.drawOutfit(outfit: PetOutfit) {
    val w = size.width
    val eyes = (EYE_LINE + 0.02f) * size.height
    when (outfit) {
        PetOutfit.NONE -> Unit
        PetOutfit.BAND -> {
            val y = 0.23f * size.height
            drawLine(Color.White, Offset(0.09f * w, y), Offset(0.91f * w, y), 15.dp.toPx())
            drawLine(BandRed, Offset(0.09f * w, y), Offset(0.91f * w, y), 11.dp.toPx())
        }
        PetOutfit.GLASSES -> {
            for (x in listOf(0.345f, 0.655f)) {
                val corner = Offset((x - 0.13f) * w, eyes - 0.11f * w)
                val lens = Size(0.26f * w, 0.22f * w)
                drawRoundRect(Color.White.copy(alpha = 0.18f), corner, lens, CornerRadius(6.dp.toPx()))
                drawRoundRect(Ink, corner, lens, CornerRadius(6.dp.toPx()), style = Stroke(3.5.dp.toPx()))
            }
            drawLine(Ink, Offset(0.475f * w, eyes), Offset(0.525f * w, eyes), 3.5.dp.toPx())
        }
        PetOutfit.MASK -> {
            drawRoundRect(Color.White, Offset(0.05f * w, eyes - 0.17f * w), Size(0.9f * w, 0.32f * w), CornerRadius(14.dp.toPx()))
            drawRoundRect(MaskBlue, Offset(0.07f * w, eyes - 0.15f * w), Size(0.86f * w, 0.28f * w), CornerRadius(12.dp.toPx()))
            for (x in listOf(0.345f, 0.655f)) {
                drawArc(
                    Color.White, 20f, 140f, false, Offset((x - 0.09f) * w, eyes - 0.1f * w), Size(0.18f * w, 0.14f * w),
                    style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}
