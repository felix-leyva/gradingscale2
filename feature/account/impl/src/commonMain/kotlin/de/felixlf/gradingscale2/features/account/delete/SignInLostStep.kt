package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_finish_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_lost_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_lost_gone
import de.felixlf.gradingscale2.core.ui.resources.account_not_now
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in_again
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Nobody but the teacher can know whether the account was deleted elsewhere, so nothing is claimed here. */
@Composable
internal fun SignInLostStep(
    uiState: DeleteAccountUIState,
    onCommand: (DeleteAccountCommand) -> Unit = {},
    onClose: () -> Unit = {},
    onSignIn: () -> Unit = {},
) = StepColumn(title = stringResource(Res.string.account_delete_finish_title)) {
    Text(text = stringResource(Res.string.account_delete_lost_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    DeletionAnswer(uiState.message)
    PrimaryButton(text = stringResource(Res.string.account_sign_in_again), isBusy = uiState.isBusy, onClick = onSignIn)
    SecondaryButton(
        text = stringResource(Res.string.account_delete_lost_gone),
        enabled = !uiState.isBusy,
        onClick = { onCommand(DeleteAccountCommand.AccountIsGone) },
    )
    CenteredLink(text = stringResource(Res.string.account_not_now), enabled = true, onClick = onClose)
}

@Preview(widthDp = 390)
@Composable
private fun SignInLostStepPreview() = AppTheme(darkTheme = false) { Surface { SignInLostStep(DeleteAccountUIState()) } }
