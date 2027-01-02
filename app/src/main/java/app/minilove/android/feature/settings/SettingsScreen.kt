package app.minilove.android.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.minilove.android.BuildConfig
import app.minilove.android.R
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.PetSize
import app.minilove.android.core.model.SeenSymbol
import app.minilove.android.core.model.ThemeChoice
import app.minilove.android.core.ui.components.LineField
import app.minilove.android.core.ui.components.LoveScreen
import app.minilove.android.core.ui.components.icon
import app.minilove.android.core.ui.formatDate
import app.minilove.android.feature.pairing.MAX_NAME
import java.time.LocalDate

private const val DAY_MS = 86_400_000L

class SettingsActions(
    val onName: (String) -> Unit = {},
    val onAddFace: () -> Unit = {},
    val onRemoveFace: () -> Unit = {},
    val onStartDay: (Long?) -> Unit = {},
    val onSymbol: (SeenSymbol) -> Unit = {},
    val onTheme: (ThemeChoice) -> Unit = {},
    val onShowPet: (Boolean) -> Unit = {},
    val onPetSize: (PetSize) -> Unit = {},
    val onOutside: (Boolean) -> Unit = {},
    val onEndPairing: () -> Unit = {},
)

private enum class Editor { NAME, PICTURE, DATE, SYMBOL, THEME, PET_SIZE, END }

private val SeenSymbol.label: Int
    get() = when (this) {
        SeenSymbol.HEART -> R.string.symbol_heart
        SeenSymbol.STAR -> R.string.symbol_star
        SeenSymbol.MOON -> R.string.symbol_moon
        SeenSymbol.SPARKLE -> R.string.symbol_sparkle
    }

private val PetSize.label: Int
    get() = when (this) {
        PetSize.SMALL -> R.string.pet_small
        PetSize.MEDIUM -> R.string.pet_medium
        PetSize.LARGE -> R.string.pet_large
    }

private val ThemeChoice.label: Int
    get() = when (this) {
        ThemeChoice.SYSTEM -> R.string.theme_system
        ThemeChoice.LIGHT -> R.string.theme_light
        ThemeChoice.DARK -> R.string.theme_dark
    }

@Composable
fun SettingsScreen(state: CoupleState, actions: SettingsActions, onBack: () -> Unit) {
    var editor by rememberSaveable { mutableStateOf<Editor?>(null) }
    LoveScreen(stringResource(R.string.settings_title), onBack = onBack) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 600.dp).padding(bottom = 24.dp)) {
                Section(R.string.settings_you)
                SettingRow(R.string.your_name, state.myName) { editor = Editor.NAME }
                SettingRow(R.string.settings_picture, stringResource(if (state.myPicture == null) R.string.off else R.string.on)) {
                    if (state.myPicture == null) actions.onAddFace() else editor = Editor.PICTURE
                }
                Section(R.string.settings_us)
                SettingRow(R.string.partner_name, state.partnerName)
                SettingRow(
                    R.string.settings_since,
                    state.startEpochDay?.let { formatDate(LocalDate.ofEpochDay(it)) } ?: stringResource(R.string.off),
                ) { editor = Editor.DATE }
                SettingRow(R.string.settings_symbol, stringResource(state.seenSymbol.label), state.seenSymbol.icon) {
                    editor = Editor.SYMBOL
                }
                Section(R.string.settings_app)
                SettingRow(R.string.settings_theme, stringResource(state.theme.label)) { editor = Editor.THEME }
                SettingRow(R.string.pet_name, stringResource(if (state.showPet) R.string.on else R.string.off)) { actions.onShowPet(!state.showPet) }
                SettingRow(R.string.pet_size, stringResource(state.petSize.label)) { editor = Editor.PET_SIZE }
                SettingRow(R.string.outside_setting, stringResource(if (state.outside) R.string.on else R.string.off)) { actions.onOutside(!state.outside) }
                SettingRow(R.string.settings_version, BuildConfig.VERSION_NAME)
                TextButton({ editor = Editor.END }, Modifier.padding(horizontal = 8.dp, vertical = 16.dp)) {
                    Text(stringResource(R.string.end_pairing), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    val close = { editor = null }
    when (editor) {
        null -> Unit
        Editor.NAME -> NameDialog(R.string.your_name, state.myName, close, actions.onName)
        Editor.PICTURE -> FaceDialog(close, actions.onAddFace, actions.onRemoveFace)
        Editor.DATE -> StartDateDialog(state.startEpochDay, close, actions.onStartDay)
        Editor.END -> ConfirmDialog(R.string.end_title, R.string.end_body, R.string.end_pairing, close, actions.onEndPairing)
        Editor.SYMBOL -> ChoiceDialog(
            R.string.settings_symbol, SeenSymbol.entries, state.seenSymbol, { it.label }, close, { it.icon }, actions.onSymbol,
        )
        Editor.THEME -> ChoiceDialog(R.string.settings_theme, ThemeChoice.entries, state.theme, { it.label }, close, onSelect = actions.onTheme)
        Editor.PET_SIZE -> ChoiceDialog(R.string.pet_size, PetSize.entries, state.petSize, { it.label }, close, onSelect = actions.onPetSize)
    }
}

@Composable
private fun Section(title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun SettingRow(label: Int, value: String, icon: Int? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        if (icon != null) Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.tertiary)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FaceDialog(onDismiss: () -> Unit, onChange: () -> Unit, onRemove: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.settings_picture), style = MaterialTheme.typography.titleLarge) },
        text = { Text(stringResource(R.string.picture_body)) },
        confirmButton = {
            TextButton({
                onDismiss()
                onChange()
            }) { Text(stringResource(R.string.face_change)) }
        },
        dismissButton = {
            TextButton({
                onDismiss()
                onRemove()
            }) { Text(stringResource(R.string.memories_remove), color = MaterialTheme.colorScheme.error) }
        },
    )
}

@Composable
private fun ConfirmDialog(title: Int, body: Int, confirm: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(title), style = MaterialTheme.typography.titleLarge) },
        text = { Text(stringResource(body)) },
        confirmButton = {
            TextButton({
                onConfirm()
                onDismiss()
            }) { Text(stringResource(confirm), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NameDialog(title: Int, current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val text = rememberTextFieldState(current)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(title), style = MaterialTheme.typography.titleLarge) },
        text = {
            LineField(text, stringResource(title), MAX_NAME, capitalization = KeyboardCapitalization.Words)
        },
        confirmButton = {
            TextButton(
                {
                    onSave(text.text.trim().toString())
                    onDismiss()
                },
                enabled = text.text.isNotBlank(),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun <T> ChoiceDialog(
    title: Int,
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    onDismiss: () -> Unit,
    icon: ((T) -> Int)? = null,
    onSelect: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(option == selected, role = Role.RadioButton) {
                                onSelect(option)
                                onDismiss()
                            },
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(option == selected, onClick = null)
                        Text(stringResource(label(option)), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        icon?.let { Icon(painterResource(it(option)), null, tint = MaterialTheme.colorScheme.tertiary) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartDateDialog(current: Long?, onDismiss: () -> Unit, onSave: (Long?) -> Unit) {
    val today = LocalDate.now()
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = (current ?: today.toEpochDay()) * DAY_MS,
        yearRange = 1950..today.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / DAY_MS <= today.toEpochDay()
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({
                onSave(picker.selectedDateMillis?.let { Math.floorDiv(it, DAY_MS) })
                onDismiss()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            if (current != null) {
                TextButton({
                    onSave(null)
                    onDismiss()
                }) { Text(stringResource(R.string.turn_off)) }
            }
            TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    ) { DatePicker(picker) }
}
