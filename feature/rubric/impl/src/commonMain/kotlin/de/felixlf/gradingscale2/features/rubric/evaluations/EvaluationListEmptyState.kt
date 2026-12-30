package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_continue_in_rubrics
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_empty
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_empty_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_no_rubric_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_list_new
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import org.jetbrains.compose.resources.stringResource

/** The FAB floats over the end of the text while it scrolls. */
private val FAB_CLEARANCE = 96.dp

/**
 * No evaluations at all, and what comes next: "New evaluation" (the FAB), or first a rubric. It scrolls, because on a
 * phone on its side with large text the button would be cut off.
 */
@Composable
internal fun EvaluationListEmptyState(
    needsRubricFirst: Boolean,
    isRubricOpen: Boolean,
    onNewRubric: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val body = if (needsRubricFirst) Res.string.rubric_evaluations_no_rubric_body else Res.string.rubric_evaluations_empty_body
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = if (needsRubricFirst) 0.dp else FAB_CLEARANCE),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EvaluationListMessage(title = stringResource(Res.string.rubric_evaluations_empty), body = stringResource(body))
        if (needsRubricFirst) {
            Button(
                onClick = onNewRubric,
                modifier = Modifier
                    .padding(start = 32.dp, end = 32.dp, bottom = 32.dp)
                    .heightIn(min = 48.dp)
                    .coachMarkAnchor(CoachMarkTarget.NewEvaluation),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(
                        if (isRubricOpen) Res.string.rubric_evaluations_continue_in_rubrics else Res.string.rubric_list_new,
                    ),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun EvaluationListEmptyStatePreview(darkTheme: Boolean, needsRubricFirst: Boolean, isRubricOpen: Boolean = false) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            EvaluationListEmptyState(needsRubricFirst, isRubricOpen, onNewRubric = {})
        }
    }

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun EvaluationListEmptyStateLightPreview() = EvaluationListEmptyStatePreview(darkTheme = false, needsRubricFirst = false)

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun EvaluationListEmptyStateNoRubricDarkPreview() = EvaluationListEmptyStatePreview(darkTheme = true, needsRubricFirst = true)

@Preview(widthDp = 320, heightDp = 600, fontScale = 2f)
@Composable
private fun EvaluationListEmptyStateRubricOpenHugeFontPreview() =
    EvaluationListEmptyStatePreview(darkTheme = false, needsRubricFirst = true, isRubricOpen = true)
