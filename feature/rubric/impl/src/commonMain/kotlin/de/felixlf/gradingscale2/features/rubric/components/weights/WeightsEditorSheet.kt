package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val SHEET_TOP_RADIUS = 28.dp
private val DRAG_HANDLE_WIDTH = 32.dp
private val DRAG_HANDLE_HEIGHT = 4.dp

/**
 * Thin stateful phone container (`28 dp` top corners, `32×4 dp` `outline` drag handle) wired to
 * the hoisted [uiModel] owned by `WeightsEditorOverlay`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightsEditorSheet(
    uiModel: WeightsEditorUIModel,
    modifier: Modifier = Modifier,
) {
    val uiState by uiModel.uiState.collectAsStateWithLifecycle()
    ModalBottomSheet(
        onDismissRequest = { uiModel.sendCommand(WeightsEditorCommand.Cancel) },
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = SHEET_TOP_RADIUS, topEnd = SHEET_TOP_RADIUS),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        dragHandle = { WeightsSheetDragHandle() },
    ) {
        WeightsEditorSheetContent(
            uiState = uiState,
            onCommand = uiModel::sendCommand,
        )
    }
}

@Composable
private fun WeightsSheetDragHandle() {
    Box(modifier = Modifier.padding(top = 14.dp, bottom = 10.dp)) {
        Surface(
            modifier = Modifier.size(width = DRAG_HANDLE_WIDTH, height = DRAG_HANDLE_HEIGHT),
            color = MaterialTheme.colorScheme.outline,
            shape = RoundedCornerShape(50),
            content = {},
        )
    }
}
