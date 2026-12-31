package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.features.import.ImportCommand
import de.felixlf.gradingscale2.entities.features.import.ImportUIState
import de.felixlf.gradingscale2.features.import.dialogs.ImportDialog

/** What a tapped official scale opens: its import dialog, or that it could not be read. */
@Composable
internal fun OfficialScaleDialogs(state: ImportUIState, onCommand: (ImportCommand) -> Unit) {
    if (state.openFailed) {
        OpenFailedDialog(onDismiss = { onCommand(ImportCommand.DismissImportDialog) })
    }
    state.displayedGradeScaleDTO?.let { scale ->
        ImportDialog(
            gradeScale = scale,
            saveFailed = state.saveFailed,
            onConfirm = { onCommand(ImportCommand.ImportGradeScale) },
            onDismiss = { onCommand(ImportCommand.DismissImportDialog) },
        )
    }
}
