package de.felixlf.gradingscale2.features.rubric.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_list_drafts
import de.felixlf.gradingscale2.core.ui.resources.rubric_list_empty
import de.felixlf.gradingscale2.core.ui.resources.rubric_list_empty_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_list_new
import de.felixlf.gradingscale2.core.ui.resources.rubric_list_rubrics
import de.felixlf.gradingscale2.core.ui.resources.rubric_list_title
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListItem
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.LocalHazeState
import de.felixlf.gradingscale2.uicomponents.adaptive.ListTopBar
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import dev.chrisbanes.haze.hazeSource
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Minimal list (OQ-1, board F5): title, Drafts / Rubrics sections, empty state and the "New rubric" FAB. */
@Composable
internal fun RubricListContent(
    uiState: RubricListUIState,
    layout: CriteriaTreeLayout,
    onCreateRubric: () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    modifier: Modifier = Modifier,
    onFindShared: (() -> Unit)? = null,
) {
    Column(modifier = modifier.hazeSource(LocalHazeState.current).fillMaxSize()) {
        ListTopBar(title = stringResource(Res.string.rubric_list_title), layout = layout) {
            if (!uiState.isLoading) CoachMarkHelpButton(CoachMarkScreen.Rubrics)
        }
        RubricList(uiState, onCreateRubric, onOpenRubric, onFindShared, Modifier.weight(1f))
    }
}

@Composable
private fun RubricList(
    uiState: RubricListUIState,
    onCreateRubric: () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onFindShared: (() -> Unit)?,
    modifier: Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        when {
            uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            uiState.isEmpty -> EmptyState(onFindShared)
            else -> LazyColumn(
                modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                onFindShared?.let { item(key = "find-shared") { FindSharedCard(onClick = it) } }
                section(Res.string.rubric_list_drafts, uiState.drafts, onOpenRubric)
                section(Res.string.rubric_list_rubrics, uiState.rubrics, onOpenRubric)
            }
        }
        ExtendedFloatingActionButton(
            onClick = onCreateRubric,
            // The button hides its text from screen readers, so the icon carries the name.
            icon = { Icon(Icons.Default.Add, contentDescription = stringResource(Res.string.rubric_list_new)) },
            text = { Text(stringResource(Res.string.rubric_list_new)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .coachMarkAnchor(CoachMarkTarget.NewRubric, isReady = !uiState.isLoading),
        )
    }
}

private fun LazyListScope.section(
    title: StringResource,
    items: List<RubricListItem>,
    onOpenRubric: (String) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = title.key) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() },
        )
    }
    items(items, key = { it.id }) { item -> RubricListRow(item = item, onClick = { onOpenRubric(item.id) }) }
}

/** It scrolls clear of the FAB on a phone on its side with large text. */
@Composable
private fun EmptyState(onFindShared: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 32.dp, top = 32.dp, end = 32.dp, bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Text(stringResource(Res.string.rubric_list_empty), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            stringResource(Res.string.rubric_list_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        onFindShared?.let { FindSharedCard(onClick = it, modifier = Modifier.padding(top = 16.dp).widthIn(max = 480.dp)) }
    }
}

private val previewState = RubricListUIState(
    isLoading = false,
    drafts = persistentListOf(RubricListItem(id = "d1", name = "", subject = null)),
    rubrics = persistentListOf(
        RubricListItem(id = "r1", name = "Oral exam, year 9", subject = "Spanish"),
        RubricListItem(id = "r2", name = "Essay", subject = null),
    ),
)

@Preview(widthDp = 390, heightDp = 600)
@Composable
private fun RubricListContentLightPreview() = AppTheme(darkTheme = false) {
    RubricListContent(
        uiState = previewState,
        layout = CriteriaTreeLayout.Phone,
        onCreateRubric = {},
        onOpenRubric = {},
        onFindShared = {},
    )
}

@Preview(widthDp = 390, heightDp = 600)
@Composable
private fun RubricListContentEmptyDarkPreview() = AppTheme(darkTheme = true) {
    RubricListContent(
        uiState = previewState.copy(drafts = persistentListOf(), rubrics = persistentListOf()),
        layout = CriteriaTreeLayout.Phone,
        onCreateRubric = {},
        onOpenRubric = {},
        onFindShared = {},
    )
}
