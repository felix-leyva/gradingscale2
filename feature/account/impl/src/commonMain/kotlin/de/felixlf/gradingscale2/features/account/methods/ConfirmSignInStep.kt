package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_methods_confirm_body
import de.felixlf.gradingscale2.core.ui.resources.account_methods_confirm_google
import de.felixlf.gradingscale2.core.ui.resources.account_methods_confirm_password
import de.felixlf.gradingscale2.core.ui.resources.account_methods_confirm_title
import de.felixlf.gradingscale2.core.ui.resources.google_g
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsStep
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIState
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.PasswordField
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Signing in once more, with a way the account has and this device can use. */
@Composable
internal fun ConfirmSignInStep(
    uiState: SignInMethodsUIState,
    password: TextFieldState,
    onCommand: (SignInMethodsCommand) -> Unit = {},
) {
    val hasPassword = uiState.methods.any { it.provider == AccountProvider.Password }
    val hasGoogle = uiState.canSignInWithGoogle && uiState.methods.any { it.provider == AccountProvider.Google }
    StepColumn(title = stringResource(Res.string.account_methods_confirm_title)) {
        Text(text = stringResource(Res.string.account_methods_confirm_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (hasGoogle) {
            SecondaryButton(
                text = stringResource(Res.string.account_methods_confirm_google),
                enabled = true,
                isBusy = uiState.isBusy,
                onClick = { onCommand(SignInMethodsCommand.ConfirmWithGoogle) },
                contentColor = MaterialTheme.colorScheme.onSurface,
                icon = painterResource(Res.drawable.google_g),
                iconTint = Color.Unspecified,
            )
        }
        if (hasPassword) PasswordConfirmation(uiState, password, onCommand)
        uiState.error?.takeUnless { hasPassword && it.isAboutPassword() }?.let { FormMessage(it.text(), isError = true) }
        BackLink(uiState.isBusy, onCommand)
    }
}

@Composable
private fun PasswordConfirmation(
    uiState: SignInMethodsUIState,
    password: TextFieldState,
    onCommand: (SignInMethodsCommand) -> Unit,
) {
    val submit = { onCommand(SignInMethodsCommand.ConfirmWithPassword(password.text.toString())) }
    PasswordField(
        state = password,
        isNewPassword = false,
        enabled = !uiState.isBusy,
        errorText = uiState.error?.takeIf { it.isAboutPassword() }?.text(),
        onDone = submit,
    )
    SecondaryButton(
        text = stringResource(Res.string.account_methods_confirm_password),
        enabled = true,
        isBusy = uiState.isBusy,
        onClick = submit,
    )
}

@Preview(widthDp = 390)
@Composable
private fun ConfirmSignInStepPreview() = AppTheme(darkTheme = false) {
    Surface { ConfirmSignInStep(previewBothMethods.copy(step = SignInMethodsStep.ConfirmSignIn), remember { TextFieldState() }) }
}
