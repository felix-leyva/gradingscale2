package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncCommand
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncStep
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIEvent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.ModalMotion
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun FirstSyncWindow(
    isAllowed: Boolean,
    isAccountWindowOpen: Boolean,
    leaveScreens: suspend () -> Unit,
    onShowingChange: (isShowing: Boolean) -> Unit,
    viewModel: FirstSyncViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, isAccountWindowOpen) {
        viewModel.sendCommand(FirstSyncCommand.AccountWindowOpen(isAccountWindowOpen))
    }
    val isShowing = isAllowed && uiState.step != FirstSyncStep.Hidden
    val currentOnShowingChange by rememberUpdatedState(onShowingChange)
    LaunchedEffect(isShowing) { currentOnShowingChange(isShowing) }

    val motion = remember { ModalMotion() }
    val scope = rememberCoroutineScope()
    val currentLeaveScreens by rememberUpdatedState(leaveScreens)
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        when (event) {
            FirstSyncUIEvent.LeaveScreens -> scope.launch {
                currentLeaveScreens()
                // A sheet on its way out has not asked to be dismissed yet, and an answer can remove data.
                val isAtRest = motion.awaitRest()
                viewModel.sendCommand(if (isAtRest) FirstSyncCommand.ScreensLeft else FirstSyncCommand.MayBeClosing)
            }
        }
    }
    if (isShowing) {
        // A sheet which was swiped away stays away: a new presentation makes a new one.
        key(uiState.presentation) {
            AdaptiveModal(
                layout = currentAdaptiveLayout(),
                onDismissRequest = { viewModel.sendCommand(FirstSyncCommand.Dismissed) },
                motion = motion,
            ) {
                FirstSyncContent(uiState, viewModel::sendCommand)
            }
        }
    }
}
