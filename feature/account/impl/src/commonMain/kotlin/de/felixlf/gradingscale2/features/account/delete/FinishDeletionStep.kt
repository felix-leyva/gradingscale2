package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_finish_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_finish_body_cancel
import de.felixlf.gradingscale2.core.ui.resources.account_delete_finish_button
import de.felixlf.gradingscale2.core.ui.resources.account_delete_finish_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_stop
import de.felixlf.gradingscale2.core.ui.resources.account_not_now
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in_again
import de.felixlf.gradingscale2.core.ui.resources.account_sign_out
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountStep
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.entities.features.account.delete.DeletionMessage
import de.felixlf.gradingscale2.entities.features.account.delete.SignInProofKind
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** A deletion that was interrupted, here or on another device. */
@Composable
internal fun FinishDeletionStep(
    uiState: DeleteAccountUIState,
    step: DeleteAccountStep.Finish,
    password: TextFieldState,
    onCommand: (DeleteAccountCommand) -> Unit = {},
    onClose: () -> Unit = {},
    onSignIn: () -> Unit = {},
) = StepColumn(title = stringResource(Res.string.account_delete_finish_title)) {
    // The other sentence says nothing about undoing, so it also fits when that is not known.
    val explanation =
        if (step.canCancel == false) Res.string.account_delete_finish_body else Res.string.account_delete_finish_body_cancel
    Text(text = stringResource(explanation), color = MaterialTheme.colorScheme.onSurfaceVariant)
    LocalDataChoice(uiState, saysCounts = true, onCommand)
    StopSharingChoice(uiState.shares, enabled = !uiState.isBusy, onCommand)
    DeletionAnswer(uiState.message, hasPasswordField = step.asksForProof && uiState.proof == SignInProofKind.Password)
    when {
        uiState.message?.asksForSignIn == true ->
            SecondaryButton(text = stringResource(Res.string.account_sign_in_again), enabled = !uiState.isBusy, onClick = onSignIn)
        step.asksForProof -> DeletionProof(uiState, password, onCommand)
        else -> SecondaryButton(
            text = stringResource(Res.string.account_delete_finish_button),
            enabled = true,
            isBusy = uiState.isBusy,
            onClick = { onCommand(DeleteAccountCommand.FinishDeleting) },
            contentColor = MaterialTheme.colorScheme.error,
        )
    }
    if (step.canCancel == true) {
        CenteredLink(
            text = stringResource(Res.string.account_delete_stop),
            enabled = !uiState.isBusy,
            onClick = { onCommand(DeleteAccountCommand.CancelDeletion) },
        )
    }
    if (step.asksForProof) {
        CenteredLink(
            text = stringResource(Res.string.account_sign_out),
            enabled = !uiState.isBusy,
            onClick = { onCommand(DeleteAccountCommand.SignOut) },
        )
    }
    CenteredLink(text = stringResource(Res.string.account_not_now), enabled = true, onClick = onClose)
}

@Preview(widthDp = 390)
@Composable
private fun FinishDeletionStepPreview() = AppTheme(darkTheme = false) {
    Surface {
        FinishDeletionStep(
            uiState = previewDeletion.copy(removesLocalData = true, message = DeletionMessage.Failed(AccountError.Offline)),
            step = DeleteAccountStep.Finish(canCancel = true),
            password = remember { TextFieldState() },
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun FinishDeletionStepProofDarkPreview() = AppTheme(darkTheme = true) {
    Surface {
        FinishDeletionStep(
            uiState = previewDeletion,
            step = DeleteAccountStep.Finish(canCancel = false, asksForProof = true),
            password = remember { TextFieldState() },
        )
    }
}
