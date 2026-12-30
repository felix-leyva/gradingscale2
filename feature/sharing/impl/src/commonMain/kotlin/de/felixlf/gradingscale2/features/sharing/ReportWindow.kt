package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.sharing.ReportCommand
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIState
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.feature.sharing.api.ModerationTarget
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/** "Report" as a sheet or dialog. It closes once the report has arrived, which a snackbar then says. */
@Composable
internal fun ReportWindow(
    id: ShareId,
    type: SharedType,
    onDismiss: () -> Unit,
    viewModel: ReportViewModel = dialogScopedViewModel(),
) = ReportModal(viewModel, onDismiss) { uiState, _ ->
    ReportContent(uiState = uiState, id = id, type = type, onCommand = viewModel::sendCommand, onClose = onDismiss)
}

/** "Report this person", which behaves like the report of an item. */
@Composable
internal fun PersonReportWindow(
    target: ModerationTarget,
    onDismiss: () -> Unit,
    viewModel: ReportViewModel = dialogScopedViewModel(),
) = ReportModal(viewModel, onDismiss) { uiState, layout ->
    PersonReportContent(uiState, target, layout, onCommand = viewModel::sendCommand, onClose = onDismiss)
}

@Composable
private fun ReportModal(
    viewModel: ReportViewModel,
    onDismiss: () -> Unit,
    content: @Composable (ReportUIState, AdaptiveLayout) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(uiState.isSent) { if (uiState.isSent) dismiss() }
    DisposableEffect(viewModel) { onDispose { viewModel.sendCommand(ReportCommand.Leave) } }
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss) { content(uiState, layout) }
}
