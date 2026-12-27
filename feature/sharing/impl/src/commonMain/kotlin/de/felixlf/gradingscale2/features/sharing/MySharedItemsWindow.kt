package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.sharing.MySharedCommand
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/** "My shared items" as a sheet or dialog. Closing it never stops a removal which is running. */
@Composable
internal fun MySharedItemsWindow(onDismiss: () -> Unit, viewModel: MySharedViewModel = dialogScopedViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.sendCommand(MySharedCommand.Load) }
    DisposableEffect(viewModel) { onDispose { viewModel.sendCommand(MySharedCommand.Leave) } }
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss, maxWidth = 560.dp) {
        MySharedContent(uiState = uiState, onCommand = viewModel::sendCommand, onClose = onDismiss)
    }
}
