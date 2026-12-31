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
import de.felixlf.gradingscale2.core.ui.resources.account_delete_calculator
import de.felixlf.gradingscale2.core.ui.resources.account_delete_keep_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_keep_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_other_data
import de.felixlf.gradingscale2.core.ui.resources.account_delete_remove_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_remove_body_counts
import de.felixlf.gradingscale2.core.ui.resources.account_delete_remove_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_unreadable
import de.felixlf.gradingscale2.core.ui.resources.account_panel_loss_old_app
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.RadioCard
import org.jetbrains.compose.resources.stringResource

/** Keep or remove what is on this device, or why there is no choice. [saysCounts] where no other text on the screen does. */
@Composable
internal fun LocalDataChoice(uiState: DeleteAccountUIState, saysCounts: Boolean, onCommand: (DeleteAccountCommand) -> Unit = {}) {
    if (!uiState.canRemove) {
        val reason = if (uiState.overview == null) Res.string.account_delete_unreadable else Res.string.account_delete_other_data
        return Text(text = stringResource(reason), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioCard(
            title = stringResource(Res.string.account_delete_keep_title),
            subtitle = stringResource(Res.string.account_delete_keep_body),
            isSelected = !uiState.removesLocalData,
            onSelect = { onCommand(DeleteAccountCommand.ChooseLocalData(removes = false)) },
            enabled = !uiState.isBusy,
        )
        RadioCard(
            title = stringResource(Res.string.account_delete_remove_title),
            subtitle = removalText(uiState, saysCounts),
            isSelected = uiState.removesLocalData,
            onSelect = { onCommand(DeleteAccountCommand.ChooseLocalData(removes = true)) },
            enabled = !uiState.isBusy,
        )
    }
}

/** The calculator is in no list and in no number, and so is the data of the previous app. */
@Composable
private fun removalText(uiState: DeleteAccountUIState, saysCounts: Boolean): String {
    val removal = uiState.overview.countsText()?.takeIf { saysCounts }
        ?.let { stringResource(Res.string.account_delete_remove_body_counts, it) }
        ?: stringResource(Res.string.account_delete_remove_body)
    val oldAppData = if (uiState.overview?.hasOldAppData == true) stringResource(Res.string.account_panel_loss_old_app) else null
    return listOfNotNull(removal, stringResource(Res.string.account_delete_calculator), oldAppData).joinToString(" ")
}

@Preview(widthDp = 390)
@Composable
private fun LocalDataChoicePreview() = AppTheme(darkTheme = false) {
    Surface { LocalDataChoice(previewDeletion.copy(removesLocalData = true), saysCounts = true) }
}

@Preview(widthDp = 390)
@Composable
private fun LocalDataChoiceUnreadableDarkPreview() = AppTheme(darkTheme = true) {
    Surface { LocalDataChoice(previewDeletion.copy(overview = null), saysCounts = true) }
}
