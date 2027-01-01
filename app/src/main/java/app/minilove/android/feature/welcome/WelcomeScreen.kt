package app.minilove.android.feature.welcome

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.minilove.android.R
import app.minilove.android.core.ui.components.LineField
import app.minilove.android.core.ui.components.PrimaryButton

const val MAX_NAME = 30

@Composable
fun WelcomeScreen(onStart: (myName: String, partnerName: String) -> Unit) {
    val mine = rememberTextFieldState()
    val partner = rememberTextFieldState()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).widthIn(max = 480.dp).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy((-16).dp),
                ) {
                    repeat(2) {
                        Box(Modifier.size(72.dp).border(5.dp, MaterialTheme.colorScheme.primary, CircleShape))
                    }
                }
                Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineMedium)
                Text(
                    stringResource(R.string.welcome_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LineField(mine, stringResource(R.string.your_name), MAX_NAME, capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
                LineField(partner, stringResource(R.string.partner_name), MAX_NAME, capitalization = KeyboardCapitalization.Words)
                PrimaryButton(
                    stringResource(R.string.welcome_start),
                    onClick = { onStart(mine.text.trim().toString(), partner.text.trim().toString()) },
                    enabled = mine.text.isNotBlank() && partner.text.isNotBlank(),
                )
                Text(
                    stringResource(R.string.test_version),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
