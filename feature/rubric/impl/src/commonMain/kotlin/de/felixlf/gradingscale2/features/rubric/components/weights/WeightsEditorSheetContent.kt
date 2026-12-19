package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Stateless phone bottom-sheet body, previewable independently of `ModalBottomSheet`.
 */
@Composable
internal fun WeightsEditorSheetContent(
    uiState: WeightsEditorUIState,
    modifier: Modifier = Modifier,
    onCommand: (WeightsEditorCommand) -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
    ) {
        WeightsEditorContent(
            uiState = uiState,
            isCompact = true,
            onCommand = onCommand,
        )
    }
}

@Composable
private fun WeightsEditorSheetContentPreview(
    darkTheme: Boolean,
    state: WeightsEditorPreviewState,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorSheetContent(uiState = state.uiState)
    }
}

@Preview(name = "Weights Sheet Light", widthDp = 360, heightDp = 800)
@Composable
private fun WeightsEditorSheetContentLightPreview(
    @PreviewParameter(WeightsEditorPreviewStateProvider::class) state: WeightsEditorPreviewState,
) = WeightsEditorSheetContentPreview(darkTheme = false, state = state)

@Preview(name = "Weights Sheet Dark", widthDp = 360, heightDp = 800)
@Composable
private fun WeightsEditorSheetContentDarkPreview(
    @PreviewParameter(WeightsEditorPreviewStateProvider::class) state: WeightsEditorPreviewState,
) = WeightsEditorSheetContentPreview(darkTheme = true, state = state)
