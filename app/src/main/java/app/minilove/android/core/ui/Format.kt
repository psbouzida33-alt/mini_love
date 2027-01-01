package app.minilove.android.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.minilove.android.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

fun formatTime(millis: Long): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

fun formatDate(date: LocalDate): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(date)

fun formatDuration(millis: Long): String = (millis / 1000).let { "%d:%02d".format(it / 60, it % 60) }

@Composable
fun dayLabel(date: LocalDate): String = when (date) {
    LocalDate.now() -> stringResource(R.string.today)
    LocalDate.now().minusDays(1) -> stringResource(R.string.yesterday)
    else -> formatDate(date)
}
