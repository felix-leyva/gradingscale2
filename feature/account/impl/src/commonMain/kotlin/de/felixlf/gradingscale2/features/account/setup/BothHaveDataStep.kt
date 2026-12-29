package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.first_sync_account_body
import de.felixlf.gradingscale2.core.ui.resources.first_sync_account_title
import de.felixlf.gradingscale2.core.ui.resources.first_sync_asked_again
import de.felixlf.gradingscale2.core.ui.resources.first_sync_both_title
import de.felixlf.gradingscale2.core.ui.resources.first_sync_cancel
import de.felixlf.gradingscale2.core.ui.resources.first_sync_combine_body
import de.felixlf.gradingscale2.core.ui.resources.first_sync_combine_title
import de.felixlf.gradingscale2.core.ui.resources.first_sync_continue
import de.felixlf.gradingscale2.core.ui.resources.first_sync_in_account
import de.felixlf.gradingscale2.core.ui.resources.first_sync_on_device
import de.felixlf.gradingscale2.core.ui.resources.first_sync_sign_out_failed
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncCommand
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncStep
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIState
import de.felixlf.gradingscale2.features.account.delete.CenteredLink
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.RadioCard
import org.jetbrains.compose.resources.stringResource

/** Both sides hold work (v1 03). */
@Composable
internal fun BothHaveDataStep(
    step: FirstSyncStep.BothHaveData,
    uiState: FirstSyncUIState,
    onCommand: (FirstSyncCommand) -> Unit = {},
) = StepColumn(title = stringResource(Res.string.first_sync_both_title)) {
    if (step.isAskedAgain) FormMessage(text = stringResource(Res.string.first_sync_asked_again), isError = false)
    CountCards(
        here = { CountCard(stringResource(Res.string.first_sync_on_device), step.question.here.countsText(), modifier = it) },
        inAccount = {
            CountCard(
                label = stringResource(Res.string.first_sync_in_account),
                counts = step.question.inAccount.countsText(),
                note = lastChangeText(step),
                modifier = it,
            )
        },
    )
    Column(modifier = Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioCard(
            title = stringResource(Res.string.first_sync_combine_title),
            subtitle = stringResource(Res.string.first_sync_combine_body),
            isSelected = !step.usesAccountOnly,
            onSelect = { onCommand(FirstSyncCommand.ChooseAccountOnly(false)) },
            enabled = !uiState.isBusy,
        )
        RadioCard(
            title = stringResource(Res.string.first_sync_account_title),
            subtitle = stringResource(Res.string.first_sync_account_body),
            isSelected = step.usesAccountOnly,
            onSelect = { onCommand(FirstSyncCommand.ChooseAccountOnly(true)) },
            enabled = !uiState.isBusy,
        )
    }
    if (uiState.hasSignOutFailed) FormMessage(text = stringResource(Res.string.first_sync_sign_out_failed), isError = true)
    PrimaryButton(text = stringResource(Res.string.first_sync_continue), isBusy = uiState.isBusy) {
        onCommand(FirstSyncCommand.Continue)
    }
    CenteredLink(text = stringResource(Res.string.first_sync_cancel), enabled = !uiState.isBusy) {
        onCommand(FirstSyncCommand.Cancel)
    }
}

@Preview(widthDp = 390)
@Composable
private fun BothHaveDataStepPreview() = AppTheme(darkTheme = false) {
    Surface { BothHaveDataStep(previewBothHaveData, FirstSyncUIState()) }
}

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun BothHaveDataStepLargeFontDarkPreview() = AppTheme(darkTheme = true) {
    Surface { BothHaveDataStep(previewBothHaveData.copy(isAskedAgain = true), FirstSyncUIState(hasSignOutFailed = true)) }
}
