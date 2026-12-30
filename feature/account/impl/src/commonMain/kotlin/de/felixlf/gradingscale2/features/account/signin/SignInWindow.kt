package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsEntry
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIEvent
import de.felixlf.gradingscale2.features.account.common.rememberWindowDismissal
import de.felixlf.gradingscale2.features.account.methods.SignInMethodsPane
import de.felixlf.gradingscale2.features.account.methods.SignInMethodsViewModel
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/**
 * The sign-in sheet or dialog, which goes on to the ways to sign in (#104). It ends with exactly one of [onDismiss],
 * [onDeleteAccount], [onSettings] and [onMySharedItems].
 */
@Composable
internal fun SignInWindow(
    onDismiss: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSettings: () -> Unit,
    onMySharedItems: (() -> Unit)?,
    viewModel: SignInViewModel = dialogScopedViewModel(),
    // Created only when the window goes on to it, so a sign-in alone never makes one.
    methodsViewModel: @Composable () -> SignInMethodsViewModel = { dialogScopedViewModel() },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnDeleteAccount by rememberUpdatedState(onDeleteAccount)
    val currentOnSettings by rememberUpdatedState(onSettings)
    val currentOnMySharedItems by rememberUpdatedState(onMySharedItems)
    var methodsEntry by rememberSaveable { mutableStateOf<SignInMethodsEntry?>(null) }
    val methods = methodsEntry?.let { methodsViewModel() }
    val dismissal = rememberWindowDismissal(
        callState = methods?.uiState ?: viewModel.uiState,
        onCancelBrowser = { viewModel.sendCommand(SignInCommand.CancelBrowserSignIn) },
        onDismiss = onDismiss,
    )
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        // No window opens for a teacher who closed this one.
        if (dismissal.isRequested) return@ObserveAsEvents dismissal.answer()
        when (event) {
            SignInUIEvent.Finished -> dismissal.answer()
            is SignInUIEvent.ShowSignInMethods -> methodsEntry = event.entry
            SignInUIEvent.DeleteAccount -> dismissal.answer { currentOnDeleteAccount() }
        }
    }
    // Not saveable, and new for every step: the password must neither reach saved state nor wait in another form.
    val password = remember(uiState.step, dismissal.isRequested) { TextFieldState() }
    if (!dismissal.isRequested) {
        AdaptiveModal(layout = currentAdaptiveLayout(), onDismissRequest = dismissal::request) {
            val entry = methodsEntry
            if (methods != null && entry != null) {
                SignInMethodsPane(
                    viewModel = methods,
                    entry = entry,
                    onDone = dismissal::request,
                )
            } else {
                SignInContent(
                    uiState = uiState,
                    password = password,
                    onCommand = viewModel::sendCommand,
                    onNotNow = dismissal::request,
                    // Both are off while a call runs, so nothing is cut off.
                    onSettings = { dismissal.answer { currentOnSettings() } },
                    onMySharedItems = onMySharedItems?.let { { dismissal.answer { currentOnMySharedItems?.invoke() } } },
                )
            }
        }
    }
}
