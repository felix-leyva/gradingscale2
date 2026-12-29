package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.gradeexport.EvaluationExportCommand
import de.felixlf.gradingscale2.entities.features.gradeexport.ExportWindowEvent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import de.felixlf.gradingscale2.utils.deviceDecimalSeparator
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/** As on the board: six criteria fit without scrolling. */
private val DialogWidth = 920.dp

/** See `EvaluationExportWindowEntry`. */
@Composable
internal fun EvaluationExportWindow(
    evaluationId: String,
    onDismiss: () -> Unit,
    viewModel: EvaluationExportViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val texts = tableTexts()
    val layout = currentAdaptiveLayout()
    LaunchedEffect(viewModel, evaluationId) { viewModel.sendCommand(EvaluationExportCommand.Load(evaluationId)) }
    ObserveAsEvents(remember(viewModel) { viewModel.eventFlow() }) { event ->
        when (event) {
            ExportWindowEvent.Close -> onDismiss()
        }
    }
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss, maxWidth = DialogWidth) {
        EvaluationExportContent(
            uiState = uiState,
            texts = texts,
            layout = layout,
            onToggleCriteria = { viewModel.sendCommand(EvaluationExportCommand.ToggleCriteria) },
            onSave = { viewModel.sendCommand(EvaluationExportCommand.Save(texts, deviceDecimalSeparator())) },
            onCopy = { viewModel.sendCommand(EvaluationExportCommand.Copy(texts, deviceDecimalSeparator())) },
            onRetry = { viewModel.sendCommand(EvaluationExportCommand.Load(evaluationId)) },
            onCancel = onDismiss,
        )
    }
}
