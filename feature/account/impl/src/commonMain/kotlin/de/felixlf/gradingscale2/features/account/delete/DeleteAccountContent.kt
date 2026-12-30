package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountStep
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.features.account.signin.BrowserWaitStep
import de.felixlf.gradingscale2.features.account.signin.LoadingStep
import de.felixlf.gradingscale2.theme.AppTheme

/** The body of the window: one screen per step. */
@Composable
internal fun DeleteAccountContent(
    uiState: DeleteAccountUIState,
    password: TextFieldState,
    onCommand: (DeleteAccountCommand) -> Unit = {},
    onClose: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    // The browser has the turn: nothing of the step is offered meanwhile.
    uiState.browserCode?.let { code ->
        return BrowserWaitStep(
            code = code,
            onOpenAgain = { onCommand(DeleteAccountCommand.OpenBrowserAgain) },
            onCancel = { onCommand(DeleteAccountCommand.CancelBrowser) },
        )
    }
    when (val step = uiState.step) {
        DeleteAccountStep.Loading -> LoadingStep()
        DeleteAccountStep.Confirm -> ConfirmDeletionStep(uiState, password, onCommand, onClose, onSignIn)
        is DeleteAccountStep.Finish -> FinishDeletionStep(uiState, step, password, onCommand, onClose, onSignIn)
        DeleteAccountStep.SignInLost -> SignInLostStep(uiState, onCommand, onClose, onSignIn)
        DeleteAccountStep.LocalData -> LocalDataStep(uiState, onCommand)
        DeleteAccountStep.DeletedElsewhere -> DeletedElsewhereStep(uiState, onCommand, onSignIn)
        is DeleteAccountStep.LocalDataFailed -> LocalDataFailedStep(
            step = step,
            isBusy = uiState.isBusy,
            isEarlierAccount = uiState.otherSession != null,
            onCommand = onCommand,
        )
        is DeleteAccountStep.Done -> DeletionDoneStep(
            step = step,
            otherSession = uiState.otherSession,
            onDeleteSignedIn = { onCommand(DeleteAccountCommand.ReadAgain) },
            onClose = onClose,
        )
        DeleteAccountStep.Cancelled -> DeletionCancelledStep(onClose)
    }
}

@Preview(widthDp = 390)
@Composable
private fun DeleteAccountContentPreview() = AppTheme(darkTheme = false) {
    Surface { DeleteAccountContent(previewDeletion, password = remember { TextFieldState() }) }
}
