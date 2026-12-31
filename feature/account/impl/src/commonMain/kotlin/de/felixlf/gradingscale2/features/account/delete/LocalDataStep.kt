package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_calculator
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_body_counts
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_earlier_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_earlier_body_counts
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_earlier_unreadable
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_keep
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_remove
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_unreadable
import de.felixlf.gradingscale2.core.ui.resources.account_delete_try_again
import de.felixlf.gradingscale2.core.ui.resources.account_panel_loss_old_app
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.entities.features.account.delete.OtherSession
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** What a deleted account left here, counted now: it can be more than when the deletion began. Closing leaves the question open. */
@Composable
internal fun LocalDataStep(uiState: DeleteAccountUIState, onCommand: (DeleteAccountCommand) -> Unit = {}) =
    StepColumn(title = stringResource(Res.string.account_delete_local_title)) {
        Text(
            text = if (uiState.otherSession == null) ownAccountText(uiState) else earlierAccountText(uiState),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (uiState.canRemove) {
            Text(stringResource(Res.string.account_delete_calculator))
            if (uiState.overview?.hasOldAppData == true) Text(stringResource(Res.string.account_panel_loss_old_app))
            SecondaryButton(
                text = stringResource(Res.string.account_delete_local_remove),
                enabled = true,
                isBusy = uiState.isBusy,
                onClick = { onCommand(DeleteAccountCommand.RemoveLocalData) },
                contentColor = MaterialTheme.colorScheme.error,
            )
        } else {
            SecondaryButton(
                text = stringResource(Res.string.account_delete_try_again),
                enabled = true,
                isBusy = uiState.isBusy,
                onClick = { onCommand(DeleteAccountCommand.ReadAgain) },
            )
        }
        CenteredLink(
            text = stringResource(Res.string.account_delete_local_keep),
            enabled = !uiState.isBusy,
            onClick = { onCommand(DeleteAccountCommand.KeepLocalData) },
        )
    }

@Composable
private fun ownAccountText(uiState: DeleteAccountUIState): String {
    val counts = uiState.overview.countsText()
    return when {
        uiState.overview == null -> stringResource(Res.string.account_delete_local_unreadable)
        counts == null -> stringResource(Res.string.account_delete_local_body)
        else -> stringResource(Res.string.account_delete_local_body_counts, counts)
    }
}

/** Who is signed in now still has an account, so "your account was deleted" would be false. */
@Composable
private fun earlierAccountText(uiState: DeleteAccountUIState): String {
    val counts = uiState.overview.countsText()
    return when {
        uiState.overview == null -> stringResource(Res.string.account_delete_local_earlier_unreadable)
        counts == null -> stringResource(Res.string.account_delete_local_earlier_body)
        else -> stringResource(Res.string.account_delete_local_earlier_body_counts, counts)
    }
}

@Preview(widthDp = 390)
@Composable
private fun LocalDataStepPreview() = AppTheme(darkTheme = false) { Surface { LocalDataStep(previewDeletion) } }

@Preview(widthDp = 390)
@Composable
private fun LocalDataStepUnreadableDarkPreview() = AppTheme(darkTheme = true) { Surface { LocalDataStep(DeleteAccountUIState()) } }

@Preview(widthDp = 390)
@Composable
private fun LocalDataStepEarlierAccountPreview() = AppTheme(darkTheme = false) {
    Surface { LocalDataStep(previewDeletion.copy(otherSession = OtherSession.SignedIn)) }
}
