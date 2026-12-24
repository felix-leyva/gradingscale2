package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_empty
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_empty_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_group_done
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_group_in_progress
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_group_not_started
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_only_archived
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_only_archived_body
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationGroup
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListSection
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIState
import de.felixlf.gradingscale2.uicomponents.adaptive.cappedFontScaleFactor
import de.felixlf.gradingscale2.uicomponents.adaptive.currentContentWidth
import org.jetbrains.compose.resources.stringResource

private val MAX_CONTENT_WIDTH = 840.dp
private val SIDE_PADDING = 16.dp

/** Medium windows are often used with a mouse. */
private val WRAPPED_FILTER_MIN_WIDTH = WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND.dp

/** Above this "evaluations" breaks in the middle of the word on a 320 dp phone. */
private const val MESSAGE_TITLE_MAX_FONT_SCALE = 1.5f

/** The class filter and the groups in one centred column; bottom padding keeps the last card clear of the FAB. */
@Composable
internal fun EvaluationListColumn(
    uiState: EvaluationListUIState,
    callbacks: EvaluationListCallbacks,
    modifier: Modifier,
) {
    LazyColumn(
        modifier = modifier.widthIn(max = MAX_CONTENT_WIDTH),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "filter", contentType = "filter") {
            EvaluationClassFilter(
                options = uiState.filterOptions,
                isWrapped = currentContentWidth() >= WRAPPED_FILTER_MIN_WIDTH,
                onChoose = callbacks.onChooseFilter,
                contentPadding = PaddingValues(horizontal = SIDE_PADDING),
            )
        }
        if (uiState.sections.isEmpty()) {
            item(key = "only-archived", contentType = "message") {
                EvaluationListMessage(
                    title = stringResource(Res.string.rubric_evaluations_only_archived),
                    body = stringResource(Res.string.rubric_evaluations_only_archived_body),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        uiState.sections.forEach { section -> section(section, callbacks) }
    }
}

/**
 * The key of a row has its group: the list holds on to its topmost row by the key, and would follow a finished evaluation
 * into "Done". With a new key it stays where it was.
 */
private fun LazyListScope.section(section: EvaluationListSection, callbacks: EvaluationListCallbacks) {
    item(key = section.group.name, contentType = "group") {
        Text(
            text = groupTitle(section.group),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = SIDE_PADDING + 4.dp)
                .padding(top = 4.dp)
                .semantics { heading() },
        )
    }
    items(section.items, key = { "${section.group.name}-${it.id}" }, contentType = { "evaluation" }) { item ->
        EvaluationListRow(
            item = item,
            onOpen = { callbacks.onOpen(item.id) },
            onStartGrading = { item.nextStudent?.let { callbacks.onStartGrading(item.id, it.studentId) } },
            modifier = Modifier.padding(horizontal = SIDE_PADDING),
        )
    }
}

@Composable
private fun groupTitle(group: EvaluationGroup): String = stringResource(
    when (group) {
        EvaluationGroup.InProgress -> Res.string.rubric_evaluations_group_in_progress
        EvaluationGroup.NotStarted -> Res.string.rubric_evaluations_group_not_started
        EvaluationGroup.Done -> Res.string.rubric_evaluations_group_done
    },
)

/** "No evaluations yet" with the hint to create one. */
@Composable
internal fun EvaluationListEmptyState(modifier: Modifier = Modifier) = EvaluationListMessage(
    title = stringResource(Res.string.rubric_evaluations_empty),
    body = stringResource(Res.string.rubric_evaluations_empty_body),
    modifier = modifier,
)

@Composable
private fun EvaluationListMessage(title: String, body: String, modifier: Modifier = Modifier) {
    val titleSizeFactor = cappedFontScaleFactor(MESSAGE_TITLE_MAX_FONT_SCALE)
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.run {
                copy(fontSize = fontSize * titleSizeFactor, lineHeight = lineHeight * titleSizeFactor)
            },
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
