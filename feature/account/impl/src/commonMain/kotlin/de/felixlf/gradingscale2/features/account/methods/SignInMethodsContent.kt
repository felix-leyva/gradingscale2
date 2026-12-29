package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsStep
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIState
import de.felixlf.gradingscale2.features.account.signin.BrowserWaitStep
import de.felixlf.gradingscale2.features.account.signin.LoadingStep
import de.felixlf.gradingscale2.theme.AppTheme

/** One screen per step. */
@Composable
internal fun SignInMethodsContent(
    uiState: SignInMethodsUIState,
    password: TextFieldState,
    onCommand: (SignInMethodsCommand) -> Unit = {},
    onDone: () -> Unit = {},
    onOpenBrowserAgain: () -> Unit = {},
    onCancelBrowser: () -> Unit = {},
) {
    // Confirming with Google on desktop happens in the browser.
    uiState.browserCode?.let { code ->
        return BrowserWaitStep(code = code, onOpenAgain = onOpenBrowserAgain, onCancel = onCancelBrowser)
    }
    when (val step = uiState.step) {
        SignInMethodsStep.Loading -> LoadingStep()
        SignInMethodsStep.Unreadable -> UnreadableMethodsStep(uiState, onCommand, onDone)
        SignInMethodsStep.List -> MethodListStep(uiState, onCommand, onDone)
        SignInMethodsStep.AddPassword -> AddPasswordStep(uiState, password, onCommand)
        is SignInMethodsStep.ConfirmRemoval -> ConfirmRemovalStep(uiState, step.provider, onCommand)
        SignInMethodsStep.ConfirmSignIn -> ConfirmSignInStep(uiState, password, onCommand)
    }
}

@Preview(widthDp = 390)
@Composable
private fun SignInMethodsContentPreview() = AppTheme(darkTheme = false) {
    Surface { SignInMethodsContent(previewMethods, password = remember { TextFieldState() }) }
}
