package app.minilove.android.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.minilove.android.R
import app.minilove.android.core.model.Mood
import app.minilove.android.core.ui.components.LineField

private val Moods = listOf("😊", "🥰", "😴", "☕", "😔", "😤", "🤒", "🎉")

@Composable
fun MoodDialog(current: Mood?, onSave: (Mood?) -> Unit, onDismiss: () -> Unit) {
    var emoji by rememberSaveable { mutableStateOf(current?.emoji ?: Moods.first()) }
    val text = rememberTextFieldState(current?.text.orEmpty())
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.mood_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FlowRow {
                    Moods.forEach {
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .selectable(it == emoji, role = Role.RadioButton) { emoji = it },
                            color = if (it == emoji) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        ) {
                            Box(contentAlignment = Alignment.Center) { Text(it, fontSize = 24.sp) }
                        }
                    }
                }
                LineField(text, stringResource(R.string.mood_text), maxLength = 24)
            }
        },
        confirmButton = {
            TextButton({ onSave(Mood(emoji, text.text.trim().toString(), System.currentTimeMillis())) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            if (current != null) TextButton({ onSave(null) }) { Text(stringResource(R.string.mood_clear)) }
            TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
