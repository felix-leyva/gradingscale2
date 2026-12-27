package de.felixlf.gradingscale2.features.dataexport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.dataexport.ExportCommand
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.deviceDecimalSeparator
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/** Wider than the other dialogs, as on the board: the counts stand on one line. */
private val DIALOG_WIDTH = 520.dp

/** "Export my data" as a sheet or dialog. Closing it ends a running export; see `ExportWindowEntry`. */
@Composable
internal fun ExportWindow(onDismiss: () -> Unit, viewModel: ExportViewModel = dialogScopedViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val csvTexts = gradesCsvTexts()
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss, maxWidth = DIALOG_WIDTH) {
        ExportContent(
            uiState = uiState,
            layout = layout,
            onToggle = { viewModel.sendCommand(ExportCommand.Toggle(it)) },
            onExport = { viewModel.sendCommand(ExportCommand.Export(csvTexts, deviceDecimalSeparator())) },
            onShowInFolder = { viewModel.sendCommand(ExportCommand.ShowInFolder) },
            onClose = onDismiss,
        )
    }
}
