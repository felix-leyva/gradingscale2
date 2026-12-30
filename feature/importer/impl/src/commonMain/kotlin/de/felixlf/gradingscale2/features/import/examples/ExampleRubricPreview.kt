package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.examples.ExamplePreviewState
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.entities.features.examples.ExampleScaleState
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleError
import de.felixlf.gradingscale2.theme.AppTheme

/** Wider than a question: whole sentences are read here. */
internal val EXAMPLE_PREVIEW_MAX_WIDTH = 640.dp

/** Everything a teacher has to know before importing. The actions stay on screen wherever the text is scrolled to. */
@Composable
internal fun ExampleRubricPreview(
    preview: ExamplePreviewState,
    onCommand: (ExampleRubricsCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ExampleRubricPreviewBody(
            example = preview.example,
            scale = preview.scale,
            modifier = Modifier.weight(1f, fill = false),
        )
        ExampleRubricImportBar(
            preview = preview,
            onImport = { onCommand(ExampleRubricsCommand.Import) },
            onCancel = { onCommand(ExampleRubricsCommand.Close) },
        )
    }
}

@Composable
private fun ExampleRubricPreviewPreview(preview: ExamplePreviewState, darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) { ExampleRubricPreview(preview, onCommand = {}) }
}

private val chosenScale = ExampleScaleState.Chosen("scale", "German grades 1 to 6")

@Preview(widthDp = 390, heightDp = 820)
@Composable
private fun ExampleRubricPreviewPhonePreview() =
    ExampleRubricPreviewPreview(ExamplePreviewState(ExamplePreviewData.oralPresentation, chosenScale), darkTheme = false)

@Preview(widthDp = 640, heightDp = 800)
@Composable
private fun ExampleRubricPreviewDialogPreview() =
    ExampleRubricPreviewPreview(ExamplePreviewState(ExamplePreviewData.oralPresentation, ExampleScaleState.Missing), darkTheme = true)

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun ExampleRubricPreviewHugePreview() = ExampleRubricPreviewPreview(
    ExamplePreviewState(ExamplePreviewData.oralPresentation, chosenScale, error = ImportExampleError.NotSaved),
    darkTheme = false,
)
