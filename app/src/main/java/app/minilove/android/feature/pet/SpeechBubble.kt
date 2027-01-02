package app.minilove.android.feature.pet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val TAIL = 20f

private val BubbleShape = GenericShape { size, _ ->
    val tail = TAIL.coerceAtMost(size.height / 4)
    val bottom = size.height - tail
    addRoundRect(RoundRect(0f, 0f, size.width, bottom, CornerRadius(bottom / 2.4f)))
    moveTo(size.width / 2 - tail, bottom - 1)
    lineTo(size.width / 2, size.height)
    lineTo(size.width / 2 + tail, bottom - 1)
    close()
}

/** White with dark text in every theme, so that it reads on any wallpaper. */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    Box(modifier.background(Color.White, BubbleShape)) {
        Text(
            text,
            color = Color(0xFF1B1B1F),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 168.dp).padding(start = 14.dp, end = 14.dp, top = 7.dp, bottom = 15.dp),
        )
    }
}
