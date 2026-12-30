package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsEntry
import de.felixlf.gradingscale2.features.account.common.rememberWindowDismissal
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/** The ways to sign in as a window of its own, opened from the account panel; closing it leads back to the app. */
@Composable
internal fun SignInMethodsWindow(
    onDismiss: () -> Unit,
    viewModel: SignInMethodsViewModel = dialogScopedViewModel(),
) {
    val dismissal = rememberWindowDismissal(
        callState = viewModel.uiState,
        onCancelBrowser = { viewModel.sendCommand(SignInMethodsCommand.CancelBrowserSignIn) },
        onDismiss = onDismiss,
    )
    if (!dismissal.isRequested) {
        AdaptiveModal(layout = currentAdaptiveLayout(), onDismissRequest = dismissal::request) {
            SignInMethodsPane(viewModel = viewModel, entry = SignInMethodsEntry.List, onDone = dismissal::request)
        }
    }
}
