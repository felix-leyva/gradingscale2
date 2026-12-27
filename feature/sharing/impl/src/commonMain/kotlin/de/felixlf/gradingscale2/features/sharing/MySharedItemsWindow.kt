package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.sharing.MySharedCommand
import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIState
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/**
 * "My shared items" as a sheet or dialog. Closing it never stops a removal which is running; [onDismissWhileStopping]
 * then has to uncover the screen on which the snackbar with the outcome shows.
 */
@Composable
internal fun MySharedItemsWindow(
    onDismiss: () -> Unit,
    onDismissWhileStopping: () -> Unit = onDismiss,
    viewModel: MySharedViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.sendCommand(MySharedCommand.Load) }
    DisposableEffect(viewModel) { onDispose { viewModel.sendCommand(MySharedCommand.Leave) } }
    val layout = currentAdaptiveLayout()
    val loaded = uiState as? MySharedUIState.Loaded
    val isAsking = loaded != null && loaded.confirming != null && !loaded.isStopping
    var answeredByDismissal by remember { mutableIntStateOf(0) }
    val close = if (loaded?.isStopping == true) onDismissWhileStopping else onDismiss
    // Back, Esc and a tap outside answer the question with "Cancel". The sheet has hidden itself by then, so it is
    // made anew for the list.
    key(answeredByDismissal) {
        AdaptiveModal(
            layout = layout,
            onDismissRequest = {
                if (isAsking) {
                    viewModel.sendCommand(MySharedCommand.CancelStop)
                    answeredByDismissal++
                } else {
                    close()
                }
            },
            maxWidth = 560.dp,
        ) {
            MySharedContent(uiState = uiState, onCommand = viewModel::sendCommand, onClose = close)
        }
    }
}
