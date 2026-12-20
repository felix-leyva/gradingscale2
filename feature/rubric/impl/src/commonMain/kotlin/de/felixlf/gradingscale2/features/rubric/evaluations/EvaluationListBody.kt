package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_empty
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_empty_body
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListItem
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIState
import org.jetbrains.compose.resources.stringResource

private val MAX_CONTENT_WIDTH = 840.dp

/** The evaluations as cards in one centred column; bottom padding keeps the last card clear of the FAB. */
@Composable
internal fun EvaluationListColumn(
    uiState: EvaluationListUIState,
    onOpen: (EvaluationListItem) -> Unit,
    onEdit: (evaluationId: String) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier = modifier.widthIn(max = MAX_CONTENT_WIDTH),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(uiState.items, key = { it.id }, contentType = { "evaluation" }) { item ->
            EvaluationListRow(item = item, onOpen = { onOpen(item) }, onEdit = { onEdit(item.id) })
        }
    }
}

/** "No evaluations yet" with the hint to create one. */
@Composable
internal fun EvaluationListEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_evaluations_empty),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(Res.string.rubric_evaluations_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
