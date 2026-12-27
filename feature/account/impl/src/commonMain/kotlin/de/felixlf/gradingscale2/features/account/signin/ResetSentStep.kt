package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_back_to_sign_in
import de.felixlf.gradingscale2.core.ui.resources.account_inbox_title
import de.felixlf.gradingscale2.core.ui.resources.account_reset_sent
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The answer to "forgot password"; it reads the same whether the address has an account or not. */
@Composable
internal fun ResetSentStep(uiState: SignInUIState, onCommand: (SignInCommand) -> Unit = {}) {
    StepColumn(title = stringResource(Res.string.account_inbox_title), icon = Icons.Outlined.Email) {
        TextWithAddress(sentence = stringResource(Res.string.account_reset_sent, uiState.email), address = uiState.email)
        PrimaryButton(
            text = stringResource(Res.string.account_back_to_sign_in),
            isBusy = uiState.isBusy,
            onClick = { onCommand(SignInCommand.ShowSignIn) },
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun ResetSentStepPreview() = AppTheme(darkTheme = false) {
    Surface { ResetSentStep(SignInUIState(step = SignInStep.ResetSent, email = "felix@example.com")) }
}
