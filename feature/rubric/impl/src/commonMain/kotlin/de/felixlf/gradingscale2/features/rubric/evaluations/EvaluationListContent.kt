package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_new
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_title
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.uicomponents.adaptive.ListTopBar
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalListNotice
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import org.jetbrains.compose.resources.stringResource

/**
 * Stateless list screen (board F1), without an arrow: it is the first screen of its part. Its own Scaffold hosts the
 * app's single snackbar host, so snackbars sit above the "New evaluation" FAB. Desktop = the same column centred.
 * [isRubricOpen] = a wizard or editor is open in Rubrics, so the button there does not start a new rubric.
 */
@Composable
internal fun EvaluationListContent(
    uiState: EvaluationListUIState,
    isRubricOpen: Boolean,
    layout: CriteriaTreeLayout,
    snackbarHostState: SnackbarHostState,
    callbacks: EvaluationListCallbacks,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ListTopBar(title = stringResource(Res.string.rubric_evaluations_title), layout = layout) {
                if (!uiState.isLoading) CoachMarkHelpButton(CoachMarkScreen.Evaluations)
            }
        },
        floatingActionButton = {
            if (!uiState.isLoading && !uiState.needsRubricFirst) {
                ExtendedFloatingActionButton(
                    onClick = callbacks.onNewEvaluation,
                    // The button hides its text from screen readers, so the icon carries the name.
                    icon = { Icon(Icons.Default.Add, contentDescription = stringResource(Res.string.rubric_evaluations_new)) },
                    text = { Text(stringResource(Res.string.rubric_evaluations_new)) },
                    modifier = Modifier.coachMarkAnchor(CoachMarkTarget.NewEvaluation),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        val body: @Composable () -> Unit = { EvaluationListBody(uiState, isRubricOpen, callbacks) }
        val notice = LocalListNotice.current
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (notice == null || uiState.isLoading) body() else notice(uiState.needsRubricFirst, uiState.isEmpty, body)
        }
    }
}

@Composable
private fun EvaluationListBody(uiState: EvaluationListUIState, isRubricOpen: Boolean, callbacks: EvaluationListCallbacks) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            uiState.isEmpty -> EvaluationListEmptyState(uiState.needsRubricFirst, isRubricOpen, callbacks.onNewRubric)
            else -> EvaluationListColumn(uiState, callbacks, Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
private fun EvaluationListContentPreview(
    darkTheme: Boolean,
    uiState: EvaluationListUIState,
    layout: CriteriaTreeLayout,
    isRubricOpen: Boolean = false,
) = AppTheme(darkTheme = darkTheme) {
    EvaluationListContent(
        uiState = uiState,
        isRubricOpen = isRubricOpen,
        layout = layout,
        snackbarHostState = remember { SnackbarHostState() },
        callbacks = EvaluationListCallbacks(),
    )
}

@FormFactorPreviews
@Composable
private fun EvaluationListContentPopulatedPreview() =
    EvaluationListContentPreview(darkTheme = false, uiState = EvaluationPreviewData.list(), layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationListContentPopulatedDarkPreview() =
    EvaluationListContentPreview(darkTheme = true, uiState = EvaluationPreviewData.list(), layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 1440, heightDp = 900)
@Composable
private fun EvaluationListContentDesktopPreview() =
    EvaluationListContentPreview(darkTheme = false, uiState = EvaluationPreviewData.list(), layout = CriteriaTreeLayout.Desktop)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationListContentEmptyPreview() = EvaluationListContentPreview(
    darkTheme = false,
    uiState = EvaluationPreviewData.listEmpty,
    layout = CriteriaTreeLayout.Phone,
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationListContentOnlyArchivedPreview() =
    EvaluationListContentPreview(darkTheme = false, uiState = EvaluationPreviewData.listOnlyArchived, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationListContentWithoutRubricDarkPreview() =
    EvaluationListContentPreview(darkTheme = true, uiState = EvaluationPreviewData.listWithoutRubric, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 520, heightDp = 312, fontScale = 2f)
@Composable
private fun EvaluationListContentContinueInRubricsPreview() = EvaluationListContentPreview(
    darkTheme = false,
    uiState = EvaluationPreviewData.listWithoutRubric,
    layout = CriteriaTreeLayout.Phone,
    isRubricOpen = true,
)
