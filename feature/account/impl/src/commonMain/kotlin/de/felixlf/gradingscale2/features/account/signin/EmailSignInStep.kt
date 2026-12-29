package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_continue_email
import de.felixlf.gradingscale2.core.ui.resources.account_error_wrong_credentials_google
import de.felixlf.gradingscale2.core.ui.resources.account_forgot_password
import de.felixlf.gradingscale2.core.ui.resources.account_new_here
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInError
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.EmailField
import de.felixlf.gradingscale2.uicomponents.account.PasswordField
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun EmailSignInStep(uiState: SignInUIState, password: TextFieldState, onCommand: (SignInCommand) -> Unit = {}) {
    val submit = { onCommand(SignInCommand.SubmitSignIn(password.text.toString())) }
    StepColumn(title = stringResource(Res.string.account_continue_email)) {
        EmailField(
            value = uiState.email,
            onValueChange = { onCommand(SignInCommand.SetEmail(it)) },
            enabled = !uiState.isBusy,
            errorText = uiState.error.textAt(SignInErrorPlace.Email),
        )
        PasswordField(
            state = password,
            isNewPassword = false,
            enabled = !uiState.isBusy,
            errorText = uiState.passwordErrorText(),
            onDone = submit,
        )
        LinkButton(
            text = stringResource(Res.string.account_forgot_password),
            enabled = !uiState.isBusy,
            onClick = { onCommand(SignInCommand.ShowForgotPassword) },
        )
        uiState.error.formText(SignInErrorPlace.Email, SignInErrorPlace.Password)?.let { FormMessage(it, isError = true) }
        PrimaryButton(text = stringResource(Res.string.account_sign_in), isBusy = uiState.isBusy, onClick = submit)
        SecondaryButton(
            text = stringResource(Res.string.account_new_here),
            enabled = !uiState.isBusy,
            onClick = { onCommand(SignInCommand.ShowCreateAccount) },
        )
        OtherWaysLink(uiState, onCommand)
    }
}

/** The server does not say whether an address signs in with Google only, so a refused password mentions it. */
@Composable
private fun SignInUIState.passwordErrorText(): String? =
    if (canUseGoogle && error == SignInError.Account(AccountError.WrongCredentials)) {
        stringResource(Res.string.account_error_wrong_credentials_google)
    } else {
        error.textAt(SignInErrorPlace.Password)
    }

@Preview(widthDp = 390)
@Composable
private fun EmailSignInStepPreview() = AppTheme(darkTheme = false) {
    Surface {
        EmailSignInStep(
            uiState = SignInUIState(step = SignInStep.EmailSignIn, email = "felix@example.com"),
            password = remember { TextFieldState() },
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun EmailSignInStepWrongPasswordDarkPreview() = AppTheme(darkTheme = true) {
    Surface {
        EmailSignInStep(
            uiState = SignInUIState(
                step = SignInStep.EmailSignIn,
                email = "felix@example.com",
                error = SignInError.Account(AccountError.WrongCredentials),
            ),
            password = remember { TextFieldState("secret123") },
        )
    }
}
