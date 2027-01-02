package app.minilove.android.feature.pet

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private class Clothes(val sleeve: Int, val trim: Int, val skin: Int, val legs: Int, val longSleeves: Boolean)

private fun color(value: Long) = value.toInt()

private val Wardrobe = mapOf(
    'a' to Clothes(color(0xff22304a), color(0xffe9edf2), color(0xffd9a184), color(0xff2d2f3a), true),
    'b' to Clothes(color(0xfff3f0ea), color(0xffcfc9bf), color(0xffa86b4c), color(0xff3a2a2e), false),
    'c' to Clothes(color(0xff222326), color(0xff4b4e55), color(0xffcf9c7c), color(0xff3d4f70), true),
    'd' to Clothes(color(0xffb9bcc4), color(0xff8d8c9a), color(0xffc99a78), color(0xff3a3d47), false),
)

private val Ink = color(0xff1b1622)
private const val White = -1

/**
 * Draws a character and everything around it, with its feet at 0,0. A direct port of Mini Hachim's drawing.
 * The head is a picture that already has its white sticker edge.
 */
class PetPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()

    private lateinit var canvas: Canvas
    private lateinit var pet: Pet
    private lateinit var pose: Pose
    private lateinit var clothes: Clothes
    private lateinit var head: Bitmap

    fun draw(on: Canvas, character: Pet, face: Bitmap?) {
        canvas = on
        pet = character
        head = face ?: DrawnHead
        clothes = Wardrobe.getValue(pet.kind)
        if (pet.isIn("sleep")) {
            sleep()
        } else {
            awake()
        }
        (pet.notice ?: pet.say.takeIf { pet.sayTime > 0 })?.let { bubble(it) }
    }

    private fun awake() {
        pose = pet.pose()
        if (pet.isIn("hang")) {
            val bar = (pet.y - pet.bar()) / pet.world.scale
            for (side in listOf(-1f, 1f)) line(2.5f, color(0xffd8c3a0), side * 50, -bar, side * 50, -220f)
            line(9f, White, -56f, -bar, 56f, -bar)
            line(5f, color(0xff4a4e5a), -56f, -bar, 56f, -bar)
        }
        val inFront = pet.state in listOf("box", "spin", "juggle", "ball", "fish", "scroll", "party")
        if (!inFront) around()
        canvas.save()
        canvas.translate(0f, -pose.up)
        canvas.scale(pose.scale, pose.scale)
        if (pet.isIn("flip")) {
            canvas.translate(0f, -76f)
            canvas.rotate(pet.dir * clamp(pet.t / 1.06f, 0f, 1f) * 360)
            canvas.translate(0f, 76f)
        }
        body(edge = true)
        body(edge = false)
        props()
        canvas.restore()
        if (inFront) around()
    }

    private fun fill(value: Int) {
        paint.style = Paint.Style.FILL
        paint.color = value
    }

    private fun stroke(width: Float, value: Int) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = width
        paint.color = value
    }

    private fun line(width: Float, value: Int, vararg points: Float) {
        val path = Path()
        path.moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
        stroke(width, value)
        canvas.drawPath(path, paint)
    }

    private fun text(value: String, x: Float, y: Float, size: Float, tint: Int, alpha: Float = 1f) {
        fill(tint)
        paint.alpha = (255 * clamp(alpha, 0f, 1f)).toInt()
        paint.textSize = size
        paint.isFakeBoldText = true
        canvas.drawText(value, x, y, paint)
        paint.alpha = 255
    }

    private fun blob(x: Float, y: Float, radius: Float, tint: Int, edge: Boolean = false) {
        fill(if (edge) White else tint)
        canvas.drawCircle(x, y, radius + if (edge) 4 else 0, paint)
        if (!edge) {
            stroke(1.8f, Ink)
            canvas.drawCircle(x, y, radius, paint)
        }
    }

    private fun box(x: Float, y: Float, w: Float, h: Float, radius: Float, tint: Int, edge: Boolean = false) {
        rect.set(x, y, x + w, y + h)
        if (edge) {
            stroke(8f, White)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        fill(if (edge) White else tint)
        canvas.drawRoundRect(rect, radius, radius, paint)
        if (!edge) {
            stroke(1.8f, Ink)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
    }

    /** A two-part arm or leg reaching from the first point towards the second. Returns where it ends. */
    private fun limb(
        x0: Float, y0: Float, x1: Float, y1: Float, length: Float, bend: Float, width: Float,
        upper: Int, lower: Int, edge: Boolean,
    ): Pair<Float, Float> {
        val reach = min(max(1f, hypot(x1 - x0, y1 - y0)), 2 * length - 0.5f)
        val angle = atan2(y1 - y0, x1 - x0)
        val opening = acos(reach / (2 * length)) * bend
        val jointX = cos(angle + opening) * length + x0
        val jointY = sin(angle + opening) * length + y0
        val endX = cos(angle) * reach + x0
        val endY = sin(angle) * reach + y0
        if (edge) {
            line(width + 9, White, x0, y0, jointX, jointY, endX, endY)
        } else {
            line(width + 3, Ink, x0, y0, jointX, jointY, endX, endY)
            line(width, lower, jointX, jointY, endX, endY)
            line(width, upper, x0, y0, jointX, jointY)
        }
        return endX to endY
    }

    private fun body(edge: Boolean) {
        val hip = -32 + pose.dy
        val shoulder = -60 + pose.dy
        if (pet.kind == 'b' && pose.bag) box(-27f, shoulder + 2, 19f, 31f, 7f, color(0xff26242b), edge)
        for (i in 0..1) {
            val foot = limb(
                if (i == 0) -8f else 8f, hip, pose.f[2 * i], pose.f[2 * i + 1] - 5, 14.5f, pose.knee[i], 11f,
                clothes.legs, clothes.legs, edge,
            )
            box(foot.first - 6, foot.second - 3, 17f, 8f, 4f, color(0xfff4f4f4), edge)
        }
        if (!pose.front) hands(shoulder, edge)
        box(-5f, shoulder - 11, 10f, 14f, 3f, clothes.skin, edge)
        box(-17f, shoulder - 3, 34f, 34f, 10f, clothes.sleeve, edge)
        if (!edge && pet.kind == 'd') {
            val stripes = floatArrayOf(-14f, 5f, -2f, 11f, 3f, 7f, 15f, 13f, -13f, 16f, -5f, 21f, 0f, 18f, 13f, 24f, -8f, 24f, 3f, 29f)
            for (i in stripes.indices step 4) {
                rect.set(stripes[i], stripes[i + 1] + shoulder, stripes[i + 2], stripes[i + 3] + shoulder)
                fill(if (i % 8 == 0) color(0xff5b5f6b) else color(0xff868a95))
                canvas.drawRoundRect(rect, 3f, 3f, paint)
            }
        }
        if (!edge) {
            val collar = Path()
            collar.moveTo(-8f, shoulder - 1)
            collar.quadTo(0f, shoulder + 6, 8f, shoulder - 1)
            stroke(if (clothes.longSleeves) 5f else 2f, clothes.trim)
            canvas.drawPath(collar, paint)
            if (pet.kind == 'a') {
                line(1.6f, clothes.trim, 0f, shoulder + 5, 0f, shoulder + 29)
            } else if (pet.kind == 'b' && pose.bag) {
                line(4f, color(0xff26242b), -10f, shoulder - 1, -10f, shoulder + 20)
            }
        }
        // The picture brings its own white edge, so the edge pass has no head to draw.
        if (!edge) {
            canvas.save()
            canvas.translate(0f, shoulder + 1)
            canvas.rotate(Math.toDegrees(pose.tilt.toDouble()).toFloat())
            face(pose.head, pet.dir)
            canvas.restore()
        }
        if (!edge && pose.front) held(shoulder)
        if (pose.front) hands(shoulder, edge)
    }

    /** The head, with its neck at 0,0 and 92 dp tall, and whatever it wears. */
    private fun face(wearing: String, mirror: Float) {
        val w = head.width.toFloat()
        val h = head.height.toFloat()
        val unit = 92 / h
        canvas.save()
        canvas.scale(mirror * unit, unit)
        canvas.translate(-w / 2, -h + 12 - 4)
        paint.style = Paint.Style.FILL
        paint.color = White
        rect.set(0f, 0f, w, h)
        canvas.drawBitmap(head, null, rect, paint)
        val eyes = h * 0.48f
        when (wearing) {
            "band" -> {
                line(w * 0.14f, White, w * 0.09f, h * 0.23f, w * 0.91f, h * 0.23f)
                line(w * 0.1f, color(0xffd92b3a), w * 0.09f, h * 0.23f, w * 0.91f, h * 0.23f)
            }
            "glasses" -> {
                for (x in listOf(0.345f, 0.655f)) {
                    rect.set(w * (x - 0.13f), eyes - w * 0.11f, w * (x + 0.13f), eyes + w * 0.11f)
                    stroke(w * 0.035f, Ink)
                    canvas.drawRoundRect(rect, w * 0.07f, w * 0.07f, paint)
                }
                line(w * 0.035f, Ink, w * 0.475f, eyes, w * 0.525f, eyes)
            }
            "mask" -> {
                rect.set(w * 0.07f, eyes - w * 0.15f, w * 0.93f, eyes + w * 0.13f)
                fill(color(0xff3350b8))
                canvas.drawRoundRect(rect, w * 0.13f, w * 0.13f, paint)
                for (x in listOf(0.345f, 0.655f)) {
                    rect.set(w * (x - 0.09f), eyes - w * 0.1f, w * (x + 0.09f), eyes + w * 0.04f)
                    stroke(w * 0.025f, White)
                    canvas.drawArc(rect, 20f, 140f, false, paint)
                }
            }
        }
        canvas.restore()
    }

    private fun hands(shoulder: Float, edge: Boolean) {
        for (i in 0..1) {
            val end = limb(
                if (i == 0) -15f else 15f, shoulder + 4, pose.h[2 * i], pose.h[2 * i + 1] + pose.dy, 18f,
                (if (i == 0) 1f else -1f) * pose.elbow, 9f,
                clothes.sleeve, if (clothes.longSleeves) clothes.sleeve else clothes.skin, edge,
            )
            blob(end.first, end.second, 5.2f, clothes.skin, edge)
        }
    }

    private fun held(shoulder: Float) {
        val t = pet.t
        when (pet.state) {
            "carry" -> icon(0f, shoulder + 18, 32f, sin(t * 7) * 3, 1f)
            "guitar" -> {
                line(7f, Ink, 6f, -33f, -36f, -57f)
                line(4f, color(0xff7a4a2a), 6f, -33f, -36f, -57f)
                blob(-1f, -36f, 9f, color(0xffe08a3c))
                blob(10f, -30f, 12f, color(0xffe08a3c))
                blob(4f, -33f, 3.5f, color(0xff3a2418))
                line(1f, White, 12f, -30f, -34f, -56f)
            }
            "book" -> {
                box(-19f, -58f, 19f, 24f, 2f, color(0xffc8453b))
                box(0f, -58f, 19f, 24f, 2f, color(0xffc8453b))
                line(1.5f, White, -14f, -50f, -5f, -50f)
                line(1.5f, White, 5f, -50f, 14f, -50f)
            }
            "scroll" -> {
                box(-9f, -64f, 18f, 30f, 4f, color(0xff22232b))
                val roll = (t * 1.2f) % 1
                box(-6f, -60f, 12f, 9 + 6 * roll, 1f, color(0xff8fd3ff))
                box(-6f, -45 + 5 * roll, 12f, 7 - 5 * roll, 1f, color(0xffff9ec1))
            }
            "tea" -> {
                val x = pose.h[2] - 2
                val y = pose.h[3] + pose.dy
                box(x - 6, y - 13, 12f, 13f, 3f, color(0xffc9742b))
                box(x - 5, y - 12, 10f, 3f, 1f, color(0xff5fa04e))
                for (i in 0..1) {
                    val rise = (t * 0.7f + i * 0.5f) % 1
                    stroke(1.8f, White)
                    paint.alpha = (200 * (1 - rise)).toInt()
                    canvas.drawCircle(x - 2 + i * 4 + sin(t * 4 + i) * 2, y - 17 - 16 * rise, 1.5f + 2 * rise, paint)
                    paint.alpha = 255
                }
            }
            "eat" -> {
                val x = pose.h[2]
                val y = pose.h[3] + pose.dy
                val slice = Path()
                slice.moveTo(x - 13, y - 8)
                slice.lineTo(x + 11, y - 15)
                slice.lineTo(x + 8, y + 7)
                slice.close()
                fill(color(0xffffc93c))
                canvas.drawPath(slice, paint)
                stroke(1.8f, Ink)
                canvas.drawPath(slice, paint)
                line(5f, color(0xffc97a34), x + 11, y - 14, x + 9, y + 6)
                blob(x + 1, y - 5, 2.3f, color(0xffd63b2f))
                blob(x + 5, y - 10, 2f, color(0xffd63b2f))
            }
            "fish" -> line(3f, color(0xff8a5a2f), 6f, -48f, 62f, -98f)
        }
    }

    private fun props() {
        val t = pet.t
        when (pet.state) {
            "work" -> {
                box(-21f, -31f, 42f, 27f, 4f, color(0xffcfd4dc))
                blob(0f, -18f, 3.5f, White)
                box(-25f, -6f, 50f, 6f, 3f, color(0xffaeb5c0))
                listOf("</>", "{ }", "#", "( )").forEachIndexed { i, symbol ->
                    val rise = (t * 0.5f + i * 0.25f) % 1
                    text(symbol, if (i % 2 == 1) 36f else -56f, -30 - 38 * rise - i * 4, 11f, color(0xffffb300), 1 - rise)
                }
            }
            "train" -> for (i in 0..2 step 2) {
                val x = pose.h[i]
                val y = pose.h[i + 1] + pose.dy
                box(x - 12, y - 2.5f, 24f, 5f, 2f, color(0xff8b8f99))
                box(x - 16, y - 8, 7f, 16f, 2.5f, color(0xff2c2b33))
                box(x + 9, y - 8, 7f, 16f, 2.5f, color(0xff2c2b33))
            }
            "selfie" -> {
                val x = pose.h[2]
                val y = pose.h[3] + pose.dy
                box(x - 6, y - 21, 13f, 22f, 3f, color(0xff22232b))
                box(x - 3.5f, y - 18, 8f, 15f, 1f, color(0xff8fd3ff))
                val flash = t % 2
                if (flash < 0.18f) {
                    fill(White)
                    paint.alpha = ((1 - flash / 0.18f) * 190).toInt()
                    canvas.drawCircle(x, y - 14, 30f, paint)
                    paint.alpha = 255
                }
            }
            "dance" -> for (i in 0..2) {
                val rise = (t * 0.6f + i / 3f) % 1
                val odd = i % 2 == 1
                text(if (odd) "♪" else "♫", if (odd) 44f else -58f, -70 - 50 * rise, 18f, color(0xffff8a3d), 1 - rise)
            }
        }
    }

    /** One of this phone's app icons, or a plain orange tile if there are none. */
    private fun icon(x: Float, y: Float, size: Float, rotation: Float, widthScale: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rotation)
        canvas.scale(widthScale, 1f)
        val half = size / 2
        rect.set(-half - 2.5f, -half - 2.5f, half + 2.5f, half + 2.5f)
        fill(White)
        canvas.drawRoundRect(rect, size * 0.3f, size * 0.3f, paint)
        rect.set(-half, -half, half, half)
        val icons = pet.world.icons
        if (icons.isEmpty()) {
            fill(color(0xfff0704a))
            canvas.drawRoundRect(rect, size * 0.25f, size * 0.25f, paint)
        } else {
            paint.color = White
            canvas.drawBitmap(icons[pet.app % icons.size], null, rect, paint)
        }
        canvas.restore()
    }

    /** What is under and around the character: wheels, wings, balls, notes, confetti. */
    private fun around() {
        val t = pet.t
        val dir = pet.dir
        when (pet.state) {
            "ride" -> {
                icon(0f, -23f, 34f, 0f, 1f)
                for (side in listOf(-1, 1)) blob(side * 11f, -4f, 4.5f, color(0xff33353f))
                for (i in 0..2) {
                    line(
                        2.5f, color(0xccffffff), -dir * (32 + 5 * i), -30f + 10 * i,
                        -dir * (46 + (t * 60 + 13 * i) % 20), -30f + 10 * i,
                    )
                }
            }
            "fly" -> {
                icon(0f, -17f, 36f, sin(t * 3) * 6, 1f)
                for (i in 0..2) {
                    line(
                        2.5f, color(0xccffffff), -dir * (30 + 5 * i), -26f + 9 * i,
                        -dir * (44 + (t * 50 + 13 * i) % 22), -26f + 9 * i,
                    )
                }
            }
            "juggle", "ball" -> {
                val beat = (t * 1.4f) % 1
                val y = -20 - 4 * beat * (1 - beat) * 60
                if (pet.isIn("juggle")) {
                    icon(40f, y, 26f, t * 200, 1f)
                } else {
                    canvas.save()
                    canvas.translate(40f, y)
                    canvas.rotate(t * 220)
                    blob(0f, 0f, 12f, White)
                    blob(0f, 0f, 3.8f, Ink)
                    for (i in 0..4) {
                        val a = i * 1.2566f
                        line(3.2f, Ink, cos(a) * 9.5f, sin(a) * 9.5f, cos(a + 0.35f) * 9.5f, sin(a + 0.35f) * 9.5f)
                    }
                    canvas.restore()
                }
            }
            "box" -> {
                val punch = abs(sin(t * 9)) * 7
                line(2f, color(0xffd8c3a0), 52f, -200f, 54 + 0.5f * punch, -76f)
                icon(55 + 0.5f * punch, -60f, 29f, -punch * 1.6f, 1f)
                if (punch > 6) text("BAM!", 28f, -86f, 12f, color(0xffffc24b))
            }
            "spin" -> {
                var turn = cos(t * 7)
                if (abs(turn) < 0.12f) turn = 0.12f
                icon(52f, -112f, 26f, 0f, turn)
            }
            "fish" -> {
                val pull = clamp(sin(t * 1.3f) * 1.5f, 0f, 1f)
                line(1.2f, White, 62f, -98f, 60f, -30 - 36 * pull)
                icon(60f, -16 - 36 * pull, 22f, sin(t * 14) * 12 * pull, 1f)
            }
            "scroll" -> for (i in 0..1) {
                val rise = (t * 0.7f + i * 0.5f) % 1
                text("♥", i * 12f + 24, -50 - 40 * rise, 13f, color(0xffff4d6d), 1 - rise)
            }
            "guitar" -> for (i in 0..2) {
                val rise = (t * 0.6f + i / 3f) % 1
                text("♪", i * 9f + 34, -40 - 60 * rise, 16f, color(0xffffc24b), 1 - rise)
            }
            "rope" -> {
                val swing = cos(t * 9)
                val rope = Path()
                rope.moveTo(-34f, -42f)
                rope.quadTo(0f, swing * 158 - 107, 34f, -42f)
                stroke(3f, color(0xffff5a5f))
                canvas.drawPath(rope, paint)
            }
            "run" -> for (i in 0..2) {
                val puff = (t * 2 + i / 3f) % 1
                fill(color(0xffe8dccb))
                paint.alpha = (170 * (1 - puff)).toInt()
                canvas.drawCircle(-dir * (18 + 40 * puff), -4 - 8 * puff, 3 + 5 * puff, paint)
                paint.alpha = 255
            }
            "zen" -> {
                for (i in 0..3) {
                    val rise = (t * 0.4f + i / 4f) % 1
                    val side = if (i % 2 == 0) -58f else 46f
                    text("✦", side + sin(i * 5 + t) * 5, -30 - 80 * rise, 11f, color(0xffffe08a), sin(rise * PI.toFloat()))
                }
                rect.set(-22f, -4f, 22f, 3f)
                fill(color(0x33000000))
                canvas.drawRoundRect(rect, 4f, 4f, paint)
            }
            "chute" -> if (pet.vy >= 0) parachute()
            "party" -> confetti()
        }
    }

    private fun parachute() {
        line(3f, color(0xff6b4a2f), 28f, -62f, 14f, -160f)
        val colors = listOf(0xffe8486b, 0xfffff3e0, 0xffe8486b, 0xfffff3e0)
        for (i in 0..3) {
            val x = i * 28f - 44
            val panel = Path()
            panel.moveTo(x, -138f)
            panel.quadTo(x + 14, -147f, x + 28, -138f)
            panel.quadTo(12 + (x + 16) * 0.75f, -168f, 12f, -172f)
            panel.quadTo(12 + (x - 12) * 0.75f, -168f, x, -138f)
            panel.close()
            fill(color(colors[i]))
            canvas.drawPath(panel, paint)
            stroke(1.6f, Ink)
            canvas.drawPath(panel, paint)
        }
    }

    private fun confetti() {
        val colors = listOf(0xffff4d6d, 0xffffc24b, 0xff46c2a8, 0xff6aa8ff, 0xffc58bff)
        val t = pet.t
        for (i in 0 until 18) {
            val fallen = (t * 0.55f + i * 0.137f) % 1
            canvas.save()
            canvas.translate((i * 53) % 136 - 68 + sin(t * 3 + i) * 4, -170 + 165 * fallen)
            canvas.rotate(t * 240 + i * 40)
            fill(color(colors[i % 5]))
            paint.alpha = (255 * min(1f, 4 * (1 - fallen))).toInt()
            rect.set(-3f, -2f, 3f, 2f)
            canvas.drawRoundRect(rect, 1f, 1f, paint)
            canvas.restore()
        }
        paint.alpha = 255
    }

    /** Lying down under a blanket, eyes covered. */
    private fun sleep() {
        val breath = sin(pet.t * 2) * 1.2f
        canvas.save()
        canvas.scale(0.8f, 0.8f)
        for (edge in listOf(true, false)) {
            if (!edge) {
                canvas.save()
                val height = when (pet.kind) {
                    'a' -> -41f
                    'c' -> -39f
                    else -> -35f
                }
                canvas.translate(-6f, height)
                canvas.rotate(-90f)
                face("mask", 1f)
                canvas.restore()
            }
            val blanket = Path()
            blanket.moveTo(-4f, 0f)
            blanket.quadTo(-10f, -48 - breath, 24f, -46 - breath)
            blanket.quadTo(78f, -42 - breath, 84f, -12f)
            blanket.quadTo(86f, 0f, 78f, 0f)
            blanket.close()
            if (edge) {
                stroke(9f, White)
                canvas.drawPath(blanket, paint)
            } else {
                fill(color(0xfff0b83c))
                canvas.drawPath(blanket, paint)
                stroke(1.8f, Ink)
                canvas.drawPath(blanket, paint)
                val fold = Path()
                fold.moveTo(4f, -3f)
                fold.quadTo(0f, -36f, 14f, -42 - breath)
                stroke(5f, color(0xfffff3c9))
                canvas.drawPath(fold, paint)
            }
        }
        for (i in 0..2) {
            val rise = (pet.t * 0.35f + i / 3f) % 1
            text("z", -40 + 18 * rise, -80 - 42 * rise, 11 + 10 * rise, color(0xff8fb4ff), 1 - rise)
        }
        canvas.restore()
    }

    private fun bubble(message: String) {
        paint.textSize = 14f
        paint.isFakeBoldText = true
        val lines = mutableListOf<String>()
        var current = ""
        for (word in message.split(" ")) {
            val longer = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(longer) > 122 && current.isNotEmpty()) {
                lines += current
                current = word
            } else {
                current = longer
            }
        }
        lines += current
        val width = lines.maxOf { paint.measureText(it) } + 18
        val height = lines.size * 17 + 8f
        val bottom = when {
            pet.isIn("sleep") -> -92f
            pet.isIn("sit") -> if (pet.seated) -150f else -136f
            pet.isIn("work") -> -142f
            pet.isIn("chute") -> -174f
            pet.isIn("fish") -> -138f
            pet.isIn("fly") || pet.isIn("zen") -> pose.scale * -138 - pose.up - 1
            else -> -154 * pose.scale - pose.up
        }
        val top = max(-199f, bottom - height)
        rect.set(-width / 2, top, width / 2, top + height)
        stroke(2f, color(0x33000000))
        canvas.drawRoundRect(rect, 10f, 10f, paint)
        fill(White)
        canvas.drawRoundRect(rect, 10f, 10f, paint)
        val tail = Path()
        tail.moveTo(-6f, top + height - 1)
        tail.lineTo(6f, top + height - 1)
        tail.lineTo(0f, top + height + 7)
        tail.close()
        canvas.drawPath(tail, paint)
        lines.forEachIndexed { i, value -> text(value, -width / 2 + 9, top + 18 + i * 17, 14f, Ink) }
    }
}
