package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIEvent
import de.felixlf.gradingscale2.features.account.common.rememberWindowDismissal
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/** The sign-in sheet or dialog. It ends with exactly one of [onDismiss], [onDeleteAccount] and [onShowSyncChanges]. */
@Composable
internal fun SignInWindow(
    onDismiss: () -> Unit,
    onDeleteAccount: () -> Unit,
    onShowSyncChanges: () -> Unit,
    viewModel: SignInViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnDeleteAccount by rememberUpdatedState(onDeleteAccount)
    val currentOnShowSyncChanges by rememberUpdatedState(onShowSyncChanges)
    val dismissal = rememberWindowDismissal(
        callState = viewModel.uiState,
        onCancelBrowser = { viewModel.sendCommand(SignInCommand.CancelBrowserSignIn) },
        onDismiss = onDismiss,
    )
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        // No window opens for a teacher who closed this one.
        if (dismissal.isRequested) return@ObserveAsEvents dismissal.answer()
        when (event) {
            SignInUIEvent.Finished -> dismissal.answer()
            SignInUIEvent.DeleteAccount -> dismissal.answer { currentOnDeleteAccount() }
            SignInUIEvent.ShowSyncChanges -> dismissal.answer { currentOnShowSyncChanges() }
        }
    }
    // Not saveable, and new for every step: the password must neither reach saved state nor wait in another form.
    val password = remember(uiState.step, dismissal.isRequested) { TextFieldState() }
    if (!dismissal.isRequested) {
        AdaptiveModal(layout = currentAdaptiveLayout(), onDismissRequest = dismissal::request) {
            SignInContent(
                uiState = uiState,
                password = password,
                onCommand = viewModel::sendCommand,
                onNotNow = dismissal::request,
            )
        }
    }
}
