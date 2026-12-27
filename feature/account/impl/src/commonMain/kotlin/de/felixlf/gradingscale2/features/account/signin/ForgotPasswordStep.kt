package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_back_to_sign_in
import de.felixlf.gradingscale2.core.ui.resources.account_reset_body
import de.felixlf.gradingscale2.core.ui.resources.account_reset_button
import de.felixlf.gradingscale2.core.ui.resources.account_reset_title
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.EmailField
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ForgotPasswordStep(uiState: SignInUIState, onCommand: (SignInCommand) -> Unit = {}) {
    val submit = { onCommand(SignInCommand.SubmitPasswordReset) }
    StepColumn(title = stringResource(Res.string.account_reset_title)) {
        Text(text = stringResource(Res.string.account_reset_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        EmailField(
            value = uiState.email,
            onValueChange = { onCommand(SignInCommand.SetEmail(it)) },
            enabled = !uiState.isBusy,
            errorText = uiState.error.textAt(SignInErrorPlace.Email),
            onDone = submit,
        )
        uiState.error.formText(SignInErrorPlace.Email)?.let { FormMessage(it, isError = true) }
        PrimaryButton(text = stringResource(Res.string.account_reset_button), isBusy = uiState.isBusy, onClick = submit)
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LinkButton(
                text = stringResource(Res.string.account_back_to_sign_in),
                enabled = !uiState.isBusy,
                onClick = { onCommand(SignInCommand.ShowSignIn) },
            )
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ForgotPasswordStepPreview() = AppTheme(darkTheme = false) {
    Surface { ForgotPasswordStep(SignInUIState(step = SignInStep.ForgotPassword, email = "felix@example.com")) }
}
