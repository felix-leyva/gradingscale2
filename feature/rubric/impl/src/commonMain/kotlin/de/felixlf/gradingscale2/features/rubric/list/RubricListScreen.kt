package de.felixlf.gradingscale2.features.rubric.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import org.koin.compose.viewmodel.koinViewModel

/** First screen of the part Rubrics: drafts and saved rubrics, FAB "New rubric" opens the wizard. */
@Composable
internal fun RubricListScreen(
    onCreateRubric: () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onFindShared: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: RubricListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RubricListContent(
        uiState = uiState,
        layout = currentCriteriaTreeLayout(),
        onCreateRubric = onCreateRubric,
        onOpenRubric = onOpenRubric,
        onFindShared = onFindShared,
        modifier = modifier,
    )
}
