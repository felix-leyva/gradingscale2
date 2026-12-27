package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.sharing.ShareCommand
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIState
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/** Wider than the other dialogs, as on the board: the form has two fields on a line. */
private val DIALOG_WIDTH = 560.dp

/** The share sheet or dialog. Closing it never stops a call which is running; it then answers by snackbar. */
@Composable
internal fun ShareWindow(
    target: ShareTarget,
    onDismiss: () -> Unit,
    signInWindow: (@Composable (onDismiss: () -> Unit) -> Unit)?,
    viewModel: ShareViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isSigningIn by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel, target) { viewModel.sendCommand(ShareCommand.Load(target)) }
    DisposableEffect(viewModel) { onDispose { viewModel.sendCommand(ShareCommand.Leave) } }
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss, maxWidth = DIALOG_WIDTH) {
        val form = uiState as? ShareUIState.Form
        ShareContent(
            uiState = uiState,
            layout = layout,
            countryName = (uiState as? ShareUIState.Done)?.country.orEmpty(),
            countryField = { modifier ->
                if (form != null) ShareCountryField(form = form, onCommand = viewModel::sendCommand, modifier = modifier)
            },
            onCommand = viewModel::sendCommand,
            onSignIn = signInWindow?.let { { isSigningIn = true } },
            onClose = onDismiss,
        )
    }
    if (isSigningIn) signInWindow?.invoke { isSigningIn = false }
}
