package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import de.felixlf.gradingscale2.utils.dialogScopedViewModel
import kotlinx.coroutines.flow.first

/**
 * The sign-in sheet or dialog. A dismiss hides it at once but is answered only when no call is running, so that the
 * ViewModel, and with it the call, stays alive until then; a wait for the browser is cancelled. [onDismiss] is called
 * exactly once, also when the sign-in finishes in the meantime.
 */
@Composable
internal fun SignInWindow(
    onDismiss: () -> Unit,
    viewModel: SignInViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isDismissRequested by rememberSaveable { mutableStateOf(false) }
    var isAnswered by remember { mutableStateOf(false) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val answer = {
        if (!isAnswered) {
            isAnswered = true
            currentOnDismiss()
        }
    }
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { answer() }
    LaunchedEffect(viewModel, isDismissRequested) {
        if (isDismissRequested) {
            // A wait for the browser would keep the call open for minutes: end it, also one which has not started yet.
            val state = viewModel.uiState.first { !it.isBusy || it.browserCode != null }
            if (state.browserCode != null) viewModel.sendCommand(SignInCommand.CancelBrowserSignIn)
            viewModel.uiState.first { !it.isBusy }
            answer()
        }
    }
    // Not saveable, and new for every step: the password must neither reach saved state nor wait in another form.
    val password = remember(uiState.step, isDismissRequested) { TextFieldState() }
    if (!isDismissRequested) {
        AdaptiveModal(layout = currentAdaptiveLayout(), onDismissRequest = { isDismissRequested = true }) {
            SignInContent(
                uiState = uiState,
                password = password,
                onCommand = viewModel::sendCommand,
                onNotNow = { isDismissRequested = true },
            )
        }
    }
}
