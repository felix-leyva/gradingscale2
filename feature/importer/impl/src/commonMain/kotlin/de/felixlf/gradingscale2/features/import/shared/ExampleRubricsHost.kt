package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.examples.ExampleListState
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.entities.features.examples.matching
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.features.import.examples.ExampleRubricModal
import de.felixlf.gradingscale2.features.import.examples.ExampleRubricsViewModel
import org.koin.compose.viewmodel.koinViewModel

/**
 * Gives [content] the examples which match [query] and shows the preview of the opened one. They are read when the rubrics
 * first show, so the grade scales ask for nothing.
 */
@Composable
internal fun ExampleRubricsHost(
    part: ImportPart,
    query: String,
    onOpenCopy: (part: ImportPart, itemId: String) -> Unit,
    viewModel: ExampleRubricsViewModel = koinViewModel(),
    content: @Composable (examples: ExampleListState, onCommand: (ExampleRubricsCommand) -> Unit) -> Unit,
) {
    val examples = if (part == ImportPart.Rubrics) matchingExamples(viewModel, query) else ExampleListState.Empty
    content(examples, viewModel::sendCommand)
    if (part == ImportPart.Rubrics) ExampleRubricModal(viewModel, onOpenCopy)
}

@Composable
private fun matchingExamples(viewModel: ExampleRubricsViewModel, query: String): ExampleListState {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    return remember(uiState.list, query) { uiState.list.matching(query) }
}
