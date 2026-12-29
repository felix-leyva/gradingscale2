package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_email
import de.felixlf.gradingscale2.core.ui.resources.account_error_invalid_email
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.keepAboveKeyboard
import de.felixlf.gradingscale2.utils.onPreviewTab
import de.felixlf.gradingscale2.utils.rememberSyncedTextFieldState
import org.jetbrains.compose.resources.stringResource

/**
 * The email address of an account. [onDone] makes it the last field of its form (the keyboard submits); without it the
 * keyboard moves on to the next field.
 */
@Composable
fun EmailField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    errorText: String?,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null,
) {
    val state = rememberSyncedTextFieldState(value, onValueChange)
    val label = stringResource(Res.string.account_email)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(text = label)
        FieldErrorBox(errorText) {
            OutlinedTextField(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .keepAboveKeyboard()
                    .onPreviewTab()
                    .semantics {
                        contentDescription = label
                        contentType = ContentType.EmailAddress
                        errorText?.let { error(it) }
                    },
                enabled = enabled,
                isError = errorText != null,
                supportingText = errorText?.let { { FieldSupportingText(text = it, isError = true) } },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Email,
                    imeAction = if (onDone == null) ImeAction.Next else ImeAction.Done,
                ),
                onKeyboardAction = onDone?.let { done -> KeyboardActionHandler { done() } },
                textStyle = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun EmailFieldErrorPreview() = AppTheme(darkTheme = false) {
    Surface {
        EmailField(
            value = "teacher@",
            onValueChange = {},
            enabled = true,
            errorText = stringResource(Res.string.account_error_invalid_email),
            modifier = Modifier.padding(16.dp),
        )
    }
}
