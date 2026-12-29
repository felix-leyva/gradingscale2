package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_all_devices
import de.felixlf.gradingscale2.core.ui.resources.account_delete_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_body_counts
import de.felixlf.gradingscale2.core.ui.resources.account_delete_cancel
import de.felixlf.gradingscale2.core.ui.resources.account_delete_title
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in_again
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.entities.features.account.delete.DeletionMessage
import de.felixlf.gradingscale2.entities.features.account.delete.SignInProofKind
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.features.account.signin.TextWithAddress
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** What goes, what stays, and the last word (v2 09). */
@Composable
internal fun ConfirmDeletionStep(
    uiState: DeleteAccountUIState,
    password: TextFieldState,
    onCommand: (DeleteAccountCommand) -> Unit = {},
    onClose: () -> Unit = {},
    onSignIn: () -> Unit = {},
) = StepColumn(title = stringResource(Res.string.account_delete_title)) {
    // Data that was never synced has no online copy, so its numbers belong to the choice instead.
    val onlineCounts = uiState.overview.countsText()?.takeIf { uiState.overview?.belongsTo == LocalDataOwner.ThisAccount }
    val everywhere = stringResource(Res.string.account_delete_all_devices)
    TextWithAddress(
        sentence = onlineCounts?.let { stringResource(Res.string.account_delete_body_counts, everywhere, it) }
            ?: stringResource(Res.string.account_delete_body, everywhere),
        address = everywhere,
    )
    LocalDataChoice(uiState, saysCounts = onlineCounts == null, onCommand)
    StopSharingChoice(uiState.shares, enabled = !uiState.isBusy, onCommand)
    DeletionAnswer(uiState.message, hasPasswordField = uiState.proof == SignInProofKind.Password)
    if (uiState.message?.asksForSignIn == true) {
        SecondaryButton(text = stringResource(Res.string.account_sign_in_again), enabled = !uiState.isBusy, onClick = onSignIn)
    } else {
        DeletionProof(uiState, password, onCommand)
    }
    CenteredLink(text = stringResource(Res.string.account_delete_cancel), enabled = true, onClick = onClose)
}

@Preview(widthDp = 390)
@Composable
private fun ConfirmDeletionStepGooglePreview() = AppTheme(darkTheme = false) {
    Surface { ConfirmDeletionStep(previewDeletion.copy(proof = SignInProofKind.Google), password = remember { TextFieldState() }) }
}

@Preview(widthDp = 390)
@Composable
private fun ConfirmDeletionStepWrongPasswordDarkPreview() = AppTheme(darkTheme = true) {
    val refused = DeletionMessage.ProofRefused(ConfirmSignInError.Failed(AccountError.WrongCredentials), isNothingChanged = true)
    Surface { ConfirmDeletionStep(previewDeletion.copy(message = refused), password = remember { TextFieldState("secret123") }) }
}
