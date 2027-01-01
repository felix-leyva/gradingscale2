package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncCommand
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncStep
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIState
import de.felixlf.gradingscale2.theme.AppTheme

/** The body of the window: one screen per step. */
@Composable
internal fun FirstSyncContent(uiState: FirstSyncUIState, onCommand: (FirstSyncCommand) -> Unit = {}) {
    when (val step = uiState.step) {
        is FirstSyncStep.BothHaveData -> BothHaveDataStep(step, uiState, onCommand)
        is FirstSyncStep.OtherAccount -> OtherAccountStep(step, uiState, onCommand)
        is FirstSyncStep.StudentDataTerms -> StudentDataTermsStep(step, uiState, onCommand)
        is FirstSyncStep.Progress -> FirstSyncProgressStep(step, onCommand)
        is FirstSyncStep.NothingChanged -> NothingChangedStep(step.obstacle, uiState.isBusy, onCommand)
        FirstSyncStep.Hidden -> Unit
    }
}

@Preview(widthDp = 390)
@Composable
private fun FirstSyncContentPreview() = AppTheme(darkTheme = false) {
    Surface { FirstSyncContent(FirstSyncUIState(step = previewBothHaveData)) }
}
