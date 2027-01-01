@file:OptIn(ExperimentalTextApi::class)

package app.minilove.android.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import app.minilove.android.R

private fun figtree(weight: FontWeight) = Font(
    resId = R.font.figtree,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val Figtree = FontFamily(
    figtree(FontWeight.Normal),
    figtree(FontWeight.Medium),
    figtree(FontWeight.SemiBold),
)

private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = Figtree,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
)

private val display = style(40, 48, FontWeight.SemiBold)
private val title = style(24, 32, FontWeight.SemiBold)
private val heading = style(18, 24, FontWeight.SemiBold)
// Messages use this style. Each one picks its direction from its own content, so Arabic and Latin can mix.
private val body = style(16, 23, FontWeight.Normal).copy(textDirection = TextDirection.Content)
private val label = style(15, 20, FontWeight.SemiBold)
private val meta = style(12, 16, FontWeight.Medium)

/** DESIGN 3.2 in Material names: display, title, heading, body, label, meta. */
internal val LoveTypography = Typography(
    displayLarge = display, displayMedium = display, displaySmall = display,
    headlineLarge = title, headlineMedium = title, headlineSmall = title,
    titleLarge = heading, titleMedium = heading, titleSmall = label,
    bodyLarge = body, bodyMedium = body, bodySmall = meta,
    labelLarge = label, labelMedium = meta, labelSmall = meta,
)
