package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun ExampleRubricsScreen(
    onOpenCopy: (part: ImportPart, itemId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExampleRubricsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ExampleRubricsContent(list = uiState.list, onCommand = viewModel::sendCommand, modifier = modifier)
    ExampleRubricModal(viewModel, onOpenCopy)
}
