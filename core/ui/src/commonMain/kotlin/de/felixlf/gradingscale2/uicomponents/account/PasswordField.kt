package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_new_password_placeholder
import de.felixlf.gradingscale2.core.ui.resources.account_password
import de.felixlf.gradingscale2.core.ui.resources.account_password_placeholder
import de.felixlf.gradingscale2.core.ui.resources.account_password_rule
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.keepAboveKeyboard
import de.felixlf.gradingscale2.utils.onPreviewTab
import org.jetbrains.compose.resources.stringResource

private const val MASK = "\u2022"

/**
 * A masked password. The caller owns [state] and must not create it with `rememberTextFieldState`: that would write the
 * password into saved instance state.
 */
@Composable
fun PasswordField(
    state: TextFieldState,
    isNewPassword: Boolean,
    enabled: Boolean,
    errorText: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(Res.string.account_password)
    val supporting = supportingText(isNewPassword, errorText)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(text = label)
        FieldErrorBox(errorText) {
            OutlinedSecureTextField(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .keepAboveKeyboard()
                    .onPreviewTab()
                    .semantics {
                        contentDescription = label
                        contentType = if (isNewPassword) ContentType.NewPassword else ContentType.Password
                        errorText?.let { error(it) }
                        maskEditableText(state)
                    },
                enabled = enabled,
                isError = errorText != null,
                placeholder = { Text(placeholderText(isNewPassword)) },
                supportingText = supporting?.let { { FieldSupportingText(text = it, isError = errorText != null) } },
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                onKeyboardAction = { onDone() },
                textStyle = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/**
 * Compose publishes a password field's real text to accessibility services; only the drawn text is masked. This wins over the field's own value because it is set on the caller's modifier. One mask per UTF-16
 * unit keeps the selection offsets valid. Autofill reads other properties and still gets the real text.
 */
private fun SemanticsPropertyReceiver.maskEditableText(state: TextFieldState) {
    editableText = AnnotatedString(MASK.repeat(state.text.length))
}

@Composable
private fun placeholderText(isNewPassword: Boolean): String = stringResource(
    if (isNewPassword) Res.string.account_new_password_placeholder else Res.string.account_password_placeholder,
)

/** An error replaces the rule; a new password shows the rule before anything is typed. */
@Composable
private fun supportingText(isNewPassword: Boolean, errorText: String?): String? =
    errorText ?: if (isNewPassword) stringResource(Res.string.account_password_rule) else null

@Preview(widthDp = 390)
@Composable
private fun PasswordFieldNewPreview() = AppTheme(darkTheme = false) {
    Surface {
        PasswordField(
            state = remember { TextFieldState() },
            isNewPassword = true,
            enabled = true,
            errorText = null,
            onDone = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
