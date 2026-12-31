package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsEvent
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents

/**
 * The preview of the opened example, over whichever screen lists the examples. An import has no message: the editor with
 * the new rubric, opened through [onOpenCopy], is the confirmation.
 */
@Composable
internal fun ExampleRubricModal(viewModel: ExampleRubricsViewModel, onOpenCopy: (part: ImportPart, itemId: String) -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.eventFlow()) { event ->
        when (event) {
            is ExampleRubricsEvent.Imported -> onOpenCopy(ImportPart.Rubrics, event.rubricId)
        }
    }
    uiState.preview?.let { preview ->
        AdaptiveModal(
            layout = currentAdaptiveLayout(),
            onDismissRequest = { viewModel.sendCommand(ExampleRubricsCommand.Close) },
            maxWidth = EXAMPLE_PREVIEW_MAX_WIDTH,
        ) {
            ExampleRubricPreview(preview = preview, onCommand = viewModel::sendCommand)
        }
    }
}
