package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.sharing.SharingRulesCommand
import de.felixlf.gradingscale2.entities.features.sharing.SharingRulesEvent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/** The sharing rules to accept. [onAccepted] comes only once the acceptance is stored. */
@Composable
internal fun SharingRulesAcceptWindow(
    onAccepted: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: SharingRulesViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.eventFlow()) { event ->
        when (event) {
            SharingRulesEvent.Accepted -> onAccepted()
        }
    }
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss, maxWidth = SHARE_DIALOG_WIDTH) {
        SharingRulesContent(
            layout = layout,
            onDismiss = onDismiss,
            onAccept = { viewModel.sendCommand(SharingRulesCommand.Accept) },
            hasChanged = uiState.hasChanged,
            isAccepting = uiState.isAccepting,
            hasFailed = uiState.hasFailed,
        )
    }
}

/** The sharing rules to read again, with "Close" only. */
@Composable
internal fun SharingRulesReadingWindow(onDismiss: () -> Unit) {
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss, maxWidth = SHARE_DIALOG_WIDTH) {
        SharingRulesContent(layout = layout, onDismiss = onDismiss, onAccept = null)
    }
}
