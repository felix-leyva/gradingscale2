package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_create_button
import de.felixlf.gradingscale2.core.ui.resources.account_create_note
import de.felixlf.gradingscale2.core.ui.resources.account_create_title
import de.felixlf.gradingscale2.core.ui.resources.account_have_account
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.PrivacyPolicyLink
import de.felixlf.gradingscale2.uicomponents.account.EmailField
import de.felixlf.gradingscale2.uicomponents.account.PasswordField
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CreateAccountStep(uiState: SignInUIState, password: TextFieldState, onCommand: (SignInCommand) -> Unit = {}) {
    val submit = { onCommand(SignInCommand.SubmitCreateAccount(password.text.toString())) }
    StepColumn(title = stringResource(Res.string.account_create_title)) {
        EmailField(
            value = uiState.email,
            onValueChange = { onCommand(SignInCommand.SetEmail(it)) },
            enabled = !uiState.isBusy,
            errorText = uiState.error.textAt(SignInErrorPlace.Email),
        )
        PasswordField(
            state = password,
            isNewPassword = true,
            enabled = !uiState.isBusy,
            errorText = uiState.error.textAt(SignInErrorPlace.Password),
            onDone = submit,
        )
        NoteCard(icon = Icons.Outlined.Email, text = stringResource(Res.string.account_create_note))
        // The window can open past the first step, so it stands here too.
        AgeNotice()
        uiState.error.formText(SignInErrorPlace.Email, SignInErrorPlace.Password)?.let { FormMessage(it, isError = true) }
        PrimaryButton(text = stringResource(Res.string.account_create_button), isBusy = uiState.isBusy, onClick = submit)
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LinkButton(
                text = stringResource(Res.string.account_have_account),
                enabled = !uiState.isBusy,
                onClick = { onCommand(SignInCommand.ShowSignIn) },
            )
            PrivacyPolicyLink()
        }
        OtherWaysLink(uiState, onCommand)
    }
}

@Preview(widthDp = 390)
@Composable
private fun CreateAccountStepPreview() = AppTheme(darkTheme = false) {
    Surface {
        CreateAccountStep(
            uiState = SignInUIState(step = SignInStep.CreateAccount, email = "felix@example.com"),
            password = remember { TextFieldState() },
        )
    }
}
