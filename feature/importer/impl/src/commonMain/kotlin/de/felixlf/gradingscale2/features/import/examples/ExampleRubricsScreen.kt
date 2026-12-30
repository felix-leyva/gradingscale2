package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsEvent
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import org.koin.compose.viewmodel.koinViewModel

/** An import has no message: the editor with the new rubric, opened through [onOpenCopy], is the confirmation. */
@Composable
internal fun ExampleRubricsScreen(
    onOpenCopy: (part: ImportPart, itemId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExampleRubricsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.eventFlow()) { event ->
        when (event) {
            is ExampleRubricsEvent.Imported -> onOpenCopy(ImportPart.Rubrics, event.rubricId)
        }
    }
    ExampleRubricsContent(list = uiState.list, onCommand = viewModel::sendCommand, modifier = modifier)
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
