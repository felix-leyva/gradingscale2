package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_done_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_elsewhere_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_elsewhere_calculator
import de.felixlf.gradingscale2.core.ui.resources.account_delete_elsewhere_continue
import de.felixlf.gradingscale2.core.ui.resources.account_delete_elsewhere_keep
import de.felixlf.gradingscale2.core.ui.resources.account_delete_elsewhere_remove
import de.felixlf.gradingscale2.core.ui.resources.account_delete_elsewhere_remove_counts
import de.felixlf.gradingscale2.core.ui.resources.account_delete_keep_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_unreadable
import de.felixlf.gradingscale2.core.ui.resources.account_panel_loss_old_app
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_remove_title
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in_again
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.RadioCard
import org.jetbrains.compose.resources.stringResource

/**
 * Another device deleted the account (screen v2 10). The app asks this by itself, so keeping is chosen, and removing names
 * all that goes. Signing in again is the way out if the account does exist.
 */
@Composable
internal fun DeletedElsewhereStep(
    uiState: DeleteAccountUIState,
    onCommand: (DeleteAccountCommand) -> Unit = {},
    onSignIn: () -> Unit = {},
) = StepColumn(title = stringResource(Res.string.account_delete_done_title)) {
    Text(text = stringResource(Res.string.account_delete_elsewhere_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (uiState.canRemove) {
        KeepOrRemove(uiState, onChoose = { removes -> onCommand(DeleteAccountCommand.ChooseLocalData(removes)) })
    } else {
        Text(text = stringResource(Res.string.account_delete_unreadable), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PrimaryButton(
        text = stringResource(Res.string.account_delete_elsewhere_continue),
        isBusy = uiState.isBusy,
        onClick = { onCommand(DeleteAccountCommand.ContinueAsChosen) },
    )
    CenteredLink(text = stringResource(Res.string.account_sign_in_again), enabled = !uiState.isBusy, onClick = onSignIn)
}

@Composable
private fun KeepOrRemove(uiState: DeleteAccountUIState, onChoose: (removes: Boolean) -> Unit) =
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioCard(
            title = stringResource(Res.string.account_delete_keep_title),
            subtitle = stringResource(Res.string.account_delete_elsewhere_keep),
            isSelected = !uiState.removesLocalData,
            enabled = !uiState.isBusy,
            onSelect = { onChoose(false) },
        )
        RadioCard(
            title = stringResource(Res.string.account_panel_sign_out_remove_title),
            subtitle = removalText(uiState),
            isSelected = uiState.removesLocalData,
            enabled = !uiState.isBusy,
            onSelect = { onChoose(true) },
        )
    }

/** The calculator is in no list and in no number, and so is the data of the previous app. */
@Composable
private fun removalText(uiState: DeleteAccountUIState): String = listOfNotNull(
    uiState.overview.countsText()?.let { stringResource(Res.string.account_delete_elsewhere_remove_counts, it) }
        ?: stringResource(Res.string.account_delete_elsewhere_remove),
    stringResource(Res.string.account_delete_elsewhere_calculator),
    if (uiState.overview?.hasOldAppData == true) stringResource(Res.string.account_panel_loss_old_app) else null,
).joinToString(" ")

@Composable
private fun DeletedElsewherePreview(darkTheme: Boolean, uiState: DeleteAccountUIState) =
    AppTheme(darkTheme = darkTheme) { Surface { DeletedElsewhereStep(uiState) } }

@Preview(widthDp = 390)
@Composable
private fun DeletedElsewhereLightPreview() = DeletedElsewherePreview(darkTheme = false, previewDeletion)

@Preview(widthDp = 390)
@Composable
private fun DeletedElsewhereOldAppDarkPreview() = DeletedElsewherePreview(
    darkTheme = true,
    previewDeletion.copy(overview = previewDeletion.overview?.copy(hasOldAppData = true), removesLocalData = true),
)

@Preview(widthDp = 390)
@Composable
private fun DeletedElsewhereUnreadablePreview() = DeletedElsewherePreview(darkTheme = false, DeleteAccountUIState())
