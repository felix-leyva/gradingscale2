package de.felixlf.gradingscale2.features.dataexport

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.dataexport.ExportKind
import de.felixlf.gradingscale2.entities.features.dataexport.ExportStep
import de.felixlf.gradingscale2.entities.features.dataexport.ExportUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout

/** The body of the export window: one screen per step. */
@Composable
internal fun ExportContent(
    uiState: ExportUIState,
    layout: AdaptiveLayout,
    onToggle: (ExportKind) -> Unit = {},
    onExport: () -> Unit = {},
    onShowInFolder: () -> Unit = {},
    onClose: () -> Unit = {},
) {
    when (val step = uiState.step) {
        ExportStep.Form -> ExportFormStep(uiState, layout, onToggle, onExport, onClose)
        is ExportStep.Saved -> ExportSavedStep(step, layout, onShowInFolder, onClose)
        is ExportStep.Failed -> ExportFailedStep(step, layout, uiState.isBusy, onExport, onClose)
    }
}

@Preview(widthDp = 390)
@Composable
private fun ExportContentPreview() = AppTheme(darkTheme = false) {
    Surface { ExportContent(ExportUIState(summary = ExportPreviewData.summary), AdaptiveLayout.Phone) }
}
