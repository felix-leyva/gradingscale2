package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIEvent
import de.felixlf.gradingscale2.features.account.common.rememberWindowDismissal
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.ModalMotion
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import de.felixlf.gradingscale2.utils.dialogScopedViewModel
import kotlinx.coroutines.launch

/** Deletes the account. It ends with exactly one of [onDismiss] and [onSignIn]. */
@Composable
internal fun DeleteAccountWindow(
    onDismiss: () -> Unit,
    onSignIn: () -> Unit,
    leaveScreens: suspend () -> Unit,
    viewModel: DeleteAccountViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dismissal = rememberWindowDismissal(
        callState = viewModel.uiState,
        onCancelBrowser = { viewModel.sendCommand(DeleteAccountCommand.CancelBrowser) },
        onDismiss = onDismiss,
    )
    val dismiss = {
        viewModel.sendCommand(DeleteAccountCommand.Dismissed)
        dismissal.request()
    }
    val motion = remember { ModalMotion() }
    val scope = rememberCoroutineScope()
    val currentLeaveScreens by rememberUpdatedState(leaveScreens)
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        when (event) {
            DeleteAccountUIEvent.Finished -> dismissal.answer()
            DeleteAccountUIEvent.LeaveScreens -> scope.launch {
                currentLeaveScreens()
                // A sheet on its way out has not asked to be dismissed yet, and what follows cannot be undone.
                val isAtRest = motion.awaitRest()
                viewModel.sendCommand(if (isAtRest) DeleteAccountCommand.ScreensLeft else DeleteAccountCommand.MayBeClosing)
            }
        }
    }
    // Not saveable, and new for every step: see SignInWindow.
    val password = remember(uiState.step, dismissal.isRequested) { TextFieldState() }
    if (!dismissal.isRequested) {
        AdaptiveModal(layout = currentAdaptiveLayout(), onDismissRequest = dismiss, motion = motion) {
            DeleteAccountContent(
                uiState = uiState,
                password = password,
                onCommand = viewModel::sendCommand,
                onClose = dismiss,
                onSignIn = { dismissal.answer(onSignIn) },
            )
        }
    }
}
