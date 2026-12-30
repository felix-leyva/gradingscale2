package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsEntry

/** The body of the window while it shows the ways to sign in. */
@Composable
internal fun SignInMethodsPane(
    viewModel: SignInMethodsViewModel,
    entry: SignInMethodsEntry,
    onDone: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.sendCommand(SignInMethodsCommand.Open(entry)) }
    // Not saveable, and new for every step: the password must neither reach saved state nor wait in another form.
    val password = remember(uiState.step) { TextFieldState() }
    SignInMethodsContent(
        uiState = uiState,
        password = password,
        onCommand = viewModel::sendCommand,
        onDone = onDone,
        onOpenBrowserAgain = { viewModel.sendCommand(SignInMethodsCommand.OpenBrowserAgain) },
        onCancelBrowser = { viewModel.sendCommand(SignInMethodsCommand.CancelBrowserSignIn) },
    )
}
