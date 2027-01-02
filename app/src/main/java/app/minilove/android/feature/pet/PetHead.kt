package app.minilove.android.feature.pet

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.createBitmap

/** The head of someone who has not chosen a photo yet. Same size and edge as a cut-out face. */
internal val DrawnHead: Bitmap by lazy {
    val bitmap = createBitmap(336, 416)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun oval(color: Long, cx: Float, cy: Float, w: Float, h: Float) {
        paint.color = color.toInt()
        canvas.drawOval(RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2), paint)
    }
    oval(0xFFFFFFFF, 168f, 208f, 324f, 416f)
    for (x in listOf(34f, 302f)) oval(0xFFFFFFFF, x, 228f, 68f, 80f)
    oval(0xFF2B1D18, 168f, 194f, 306f, 356f)
    for (x in listOf(36f, 300f)) oval(0xFFE0AC86, x, 228f, 44f, 56f)
    oval(0xFFE0AC86, 168f, 238f, 276f, 326f)
    for (x in listOf(116f, 220f)) {
        oval(0xFF1B1B1F, x, 212f, 32f, 34f)
        paint.color = 0xFF2B1D18.toInt()
        paint.strokeWidth = 13f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(x - 26, 168f, x + 26, 168f, paint)
    }
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 11f
    paint.color = 0xFF1B1B1F.toInt()
    canvas.drawArc(RectF(122f, 260f, 214f, 320f), 20f, 140f, false, paint)
    bitmap
}
