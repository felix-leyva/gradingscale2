package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.keepAboveKeyboard
import de.felixlf.gradingscale2.utils.onPreviewTab
import de.felixlf.gradingscale2.utils.rememberSyncedTextFieldState

/** Label above the field, and also the field's name for a screen reader, which would not read it otherwise. */
@Composable
internal fun ShareTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    errorText: String? = null,
) {
    val state = rememberSyncedTextFieldState(value, onValueChange)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .keepAboveKeyboard()
                .onPreviewTab()
                .semantics {
                    contentDescription = label
                    errorText?.let { error(it) }
                },
            enabled = enabled,
            isError = errorText != null,
            supportingText = errorText?.let { { Text(it) } },
            placeholder = placeholder?.let { { Text(text = it, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun ShareTextFieldErrorPreview() = AppTheme(darkTheme = false) {
    Surface {
        ShareTextField(
            value = "Spanish",
            onValueChange = {},
            label = "Subject (optional)",
            enabled = true,
            errorText = "Use at most 80 characters.",
        )
    }
}
