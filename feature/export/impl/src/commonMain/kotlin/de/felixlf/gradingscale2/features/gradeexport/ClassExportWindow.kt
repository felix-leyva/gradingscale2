package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportCommand
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportStep
import de.felixlf.gradingscale2.entities.features.gradeexport.ExportWindowEvent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import de.felixlf.gradingscale2.utils.deviceDecimalSeparator
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

private val DialogWidth = 560.dp

/** See `ClassExportWindowEntry`. */
@Composable
internal fun ClassExportWindow(
    classId: String,
    onDismiss: () -> Unit,
    viewModel: ClassExportViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val texts = tableTexts()
    val layout = currentAdaptiveLayout()
    LaunchedEffect(viewModel, classId) { viewModel.sendCommand(ClassExportCommand.Load(classId)) }
    ObserveAsEvents(remember(viewModel) { viewModel.eventFlow() }) { event ->
        when (event) {
            ExportWindowEvent.Close -> onDismiss()
        }
    }
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss, maxWidth = DialogWidth) {
        when (uiState.step) {
            ClassExportStep.ChooseEvaluations ->
                ChooseEvaluationsStep(uiState = uiState, layout = layout, onCommand = viewModel::sendCommand, onCancel = onDismiss)
            ClassExportStep.Deliver -> DeliverClassStep(
                uiState = uiState,
                layout = layout,
                onSave = { viewModel.sendCommand(ClassExportCommand.Save(texts, deviceDecimalSeparator())) },
                onCopy = { viewModel.sendCommand(ClassExportCommand.Copy(texts, deviceDecimalSeparator())) },
                onRetry = { viewModel.sendCommand(ClassExportCommand.Continue) },
                onBack = { viewModel.sendCommand(ClassExportCommand.Back) },
            )
        }
    }
}
