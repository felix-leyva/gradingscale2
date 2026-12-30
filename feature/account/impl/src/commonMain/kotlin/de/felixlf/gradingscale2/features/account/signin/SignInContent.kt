package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.theme.AppTheme

/** The body of the sign-in window: one screen per step. */
@Composable
internal fun SignInContent(
    uiState: SignInUIState,
    password: TextFieldState,
    onCommand: (SignInCommand) -> Unit = {},
    onNotNow: () -> Unit = {},
    onSettings: () -> Unit = {},
    onMySharedItems: (() -> Unit)? = null,
) {
    // The browser has the turn: nothing of the step is offered meanwhile.
    uiState.browserCode?.let { code ->
        return BrowserWaitStep(
            code = code,
            onOpenAgain = { onCommand(SignInCommand.OpenBrowserAgain) },
            onCancel = { onCommand(SignInCommand.CancelBrowserSignIn) },
        )
    }
    when (val step = uiState.step) {
        SignInStep.Loading -> LoadingStep()
        SignInStep.Providers -> ProvidersStep(uiState, onCommand, onNotNow, onSettings, onMySharedItems)
        SignInStep.EmailSignIn -> EmailSignInStep(uiState, password, onCommand)
        SignInStep.CreateAccount -> CreateAccountStep(uiState, password, onCommand)
        SignInStep.ForgotPassword -> ForgotPasswordStep(uiState, onCommand)
        SignInStep.ResetSent -> ResetSentStep(uiState, onCommand)
        is SignInStep.CheckInbox -> CheckInboxStep(uiState, step.mail, onCommand, onSettings)
        is SignInStep.AlreadyHasAccount -> AlreadyHasAccountStep(uiState, step, password, onCommand)
        SignInStep.SignedIn -> SignedInStep(uiState, onDone = onNotNow)
    }
}

@Preview(widthDp = 390)
@Composable
private fun SignInContentPreview() = AppTheme(darkTheme = false) {
    Surface {
        SignInContent(
            uiState = SignInUIState(step = SignInStep.EmailSignIn, email = "felix@example.com"),
            password = remember { TextFieldState() },
        )
    }
}
