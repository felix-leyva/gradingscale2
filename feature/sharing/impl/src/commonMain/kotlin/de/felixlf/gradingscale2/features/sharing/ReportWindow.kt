package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.sharing.ReportCommand
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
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
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(uiState.isSent) { if (uiState.isSent) dismiss() }
    DisposableEffect(viewModel) { onDispose { viewModel.sendCommand(ReportCommand.Leave) } }
    AdaptiveModal(layout = currentAdaptiveLayout(), onDismissRequest = onDismiss) {
        ReportContent(uiState = uiState, id = id, type = type, onCommand = viewModel::sendCommand, onClose = onDismiss)
    }
}
