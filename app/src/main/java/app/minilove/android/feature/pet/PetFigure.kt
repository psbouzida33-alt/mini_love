package app.minilove.android.feature.pet

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp

/** One character standing still in a given activity, for showing how a face looks. */
@Composable
fun PetFigure(act: String, head: Bitmap?, modifier: Modifier = Modifier, kind: Char = 'c') {
    val pet = remember(act, kind) {
        Pet(kind, PetWorld(150f, 200f, 1f)).also {
            it.state = act
            it.t = 0.4f
            it.y = 200f
        }
    }
    val painter = remember { PetPainter() }
    Canvas(modifier.size(150.dp, 208.dp)) {
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.save()
            canvas.scale(density, density)
            canvas.translate(75f, 200f)
            painter.draw(canvas, pet, head)
            canvas.restore()
        }
    }
}
