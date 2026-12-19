package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

private val DIALOG_MAX_WIDTH = 780.dp
private val DIALOG_CORNER_RADIUS = 28.dp

/**
 * Stateless desktop dialog body (`28 dp` corners, `maxWidth = 780 dp`, `24 dp` padding on
 * `surfaceContainer`), previewable independently of `Dialog`.
 */
@Composable
internal fun WeightsEditorDialogContent(
    uiState: WeightsEditorUIState,
    modifier: Modifier = Modifier,
    onCommand: (WeightsEditorCommand) -> Unit = {},
) {
    Surface(
        modifier = modifier.widthIn(max = DIALOG_MAX_WIDTH),
        shape = RoundedCornerShape(DIALOG_CORNER_RADIUS),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            WeightsEditorContent(
                uiState = uiState,
                isCompact = false,
                onCommand = onCommand,
            )
        }
    }
}

@Composable
private fun WeightsEditorDialogContentPreview(
    darkTheme: Boolean,
    state: WeightsEditorPreviewState,
) = AppTheme(darkTheme = darkTheme) {
    Box(modifier = Modifier.padding(24.dp)) {
        WeightsEditorDialogContent(uiState = state.uiState)
    }
}

@Preview(name = "Weights Dialog Light", widthDp = 860, heightDp = 640)
@Composable
private fun WeightsEditorDialogContentLightPreview(
    @PreviewParameter(WeightsEditorPreviewStateProvider::class) state: WeightsEditorPreviewState,
) = WeightsEditorDialogContentPreview(darkTheme = false, state = state)

@Preview(name = "Weights Dialog Dark", widthDp = 860, heightDp = 640)
@Composable
private fun WeightsEditorDialogContentDarkPreview(
    @PreviewParameter(WeightsEditorPreviewStateProvider::class) state: WeightsEditorPreviewState,
) = WeightsEditorDialogContentPreview(darkTheme = true, state = state)
