package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Thin stateful desktop dialog container wired to the hoisted [uiModel] owned by
 * `WeightsEditorOverlay`. Disables platform default width so the `240 dp` donut and rows fit cleanly.
 */
@Composable
internal fun WeightsEditorDialog(
    uiModel: WeightsEditorUIModel,
    modifier: Modifier = Modifier,
) {
    val uiState by uiModel.uiState.collectAsStateWithLifecycle()
    Dialog(
        onDismissRequest = { uiModel.sendCommand(WeightsEditorCommand.Cancel) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        WeightsEditorDialogContent(
            uiState = uiState,
            modifier = modifier.padding(24.dp),
            onCommand = uiModel::sendCommand,
        )
    }
}
