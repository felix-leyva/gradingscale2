package de.felixlf.gradingscale2.features.rubric.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.rubric.overview.RubricOverviewCommand
import org.koin.compose.viewmodel.koinViewModel

/** Placeholder target of EditRubricRoute until the rubric editor (#20) exists (OQ-1). */
@Composable
internal fun RubricOverviewScreen(
    rubricId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RubricOverviewViewModel = koinViewModel(key = rubricId),
) {
    LaunchedEffect(rubricId) { viewModel.sendCommand(RubricOverviewCommand.Load(rubricId)) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RubricOverviewContent(uiState = uiState, onBack = onBack, modifier = modifier)
}
