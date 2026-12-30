package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.example_rubric_cancel
import de.felixlf.gradingscale2.core.ui.resources.example_rubric_import
import de.felixlf.gradingscale2.core.ui.resources.example_rubric_not_saved
import de.felixlf.gradingscale2.core.ui.resources.example_rubric_scale_missing
import de.felixlf.gradingscale2.entities.features.examples.ExamplePreviewState
import de.felixlf.gradingscale2.entities.features.examples.ExampleScaleState
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleError
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Below the scrolled text, with the reason of a failed import, so that both are always in view. */
@Composable
internal fun ExampleRubricImportBar(
    preview: ExamplePreviewState,
    onImport: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (preview.isImporting) LinearProgressIndicator(Modifier.fillMaxWidth()) else HorizontalDivider()
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            preview.error?.let { ErrorText(it) }
            Actions(canImport = preview.canImport, onImport = onImport, onCancel = onCancel)
        }
    }
}

@Composable
private fun ErrorText(error: ImportExampleError) {
    val text = when (error) {
        ImportExampleError.ScaleMissing -> stringResource(Res.string.example_rubric_scale_missing)
        ImportExampleError.NotSaved -> stringResource(Res.string.example_rubric_not_saved)
    }
    Text(
        text = text,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Below each other where the two do not fit on a line. */
@Composable
private fun Actions(canImport: Boolean, onImport: () -> Unit, onCancel: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val size = Modifier.weight(1f).widthIn(min = 120.dp).heightIn(min = 48.dp)
        OutlinedButton(onClick = onCancel, modifier = size) { Text(stringResource(Res.string.example_rubric_cancel)) }
        Button(onClick = onImport, modifier = size, enabled = canImport) { Text(stringResource(Res.string.example_rubric_import)) }
    }
}

@Composable
private fun ImportBarPreview(preview: ExamplePreviewState, darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface { ExampleRubricImportBar(preview, onImport = {}, onCancel = {}) }
}

@Preview(widthDp = 390)
@Composable
private fun ExampleRubricImportBarDisabledPreview() =
    ImportBarPreview(ExamplePreviewState(ExamplePreviewData.oralPresentation, ExampleScaleState.Missing), darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ExampleRubricImportBarErrorPreview() = ImportBarPreview(
    ExamplePreviewState(
        example = ExamplePreviewData.oralPresentation,
        scale = ExampleScaleState.Chosen("scale", "Points"),
        error = ImportExampleError.ScaleMissing,
    ),
    darkTheme = true,
)
