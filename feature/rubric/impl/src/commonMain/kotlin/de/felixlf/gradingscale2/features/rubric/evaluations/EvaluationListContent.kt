package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_not_found
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_back_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_new
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_subtitle
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_title
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListItem
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.EvaluationTopBar
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * Stateless list screen (no board: built from the Rubrics tab and editor pieces). Its own Scaffold hosts the app's
 * single snackbar host, so snackbars sit above the "New evaluation" FAB. Desktop = the same column centred.
 */
@Composable
internal fun EvaluationListContent(
    uiState: EvaluationListUIState,
    layout: CriteriaTreeLayout,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onNewEvaluation: () -> Unit,
    onOpen: (EvaluationListItem) -> Unit,
    onEdit: (evaluationId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showsList = !uiState.isLoading && !uiState.isMissing
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            EvaluationTopBar(
                title = stringResource(Res.string.rubric_evaluations_title),
                subtitle = uiState.rubricName.takeIf { showsList }
                    ?.let { stringResource(Res.string.rubric_evaluations_subtitle, nameOrMissing(it)) },
                backContentDescription = stringResource(Res.string.rubric_evaluations_back_cd),
                onBack = onBack,
                layout = layout,
            )
        },
        floatingActionButton = {
            if (showsList) {
                ExtendedFloatingActionButton(
                    onClick = onNewEvaluation,
                    // The button hides its text from screen readers, so the icon carries the name.
                    icon = { Icon(Icons.Default.Add, contentDescription = stringResource(Res.string.rubric_evaluations_new)) },
                    text = { Text(stringResource(Res.string.rubric_evaluations_new)) },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                uiState.isMissing -> Text(
                    text = stringResource(Res.string.rubric_editor_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
                uiState.isEmpty -> EvaluationListEmptyState(modifier = Modifier.align(Alignment.Center))
                else -> EvaluationListColumn(uiState, onOpen, onEdit, Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

@Composable
private fun EvaluationListContentPreview(darkTheme: Boolean, uiState: EvaluationListUIState, layout: CriteriaTreeLayout) =
    AppTheme(darkTheme = darkTheme) {
        EvaluationListContent(
            uiState = uiState,
            layout = layout,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onNewEvaluation = {},
            onOpen = {},
            onEdit = {},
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
    uiState = EvaluationPreviewData.list(items = persistentListOf()),
    layout = CriteriaTreeLayout.Phone,
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationListContentMissingDarkPreview() =
    EvaluationListContentPreview(darkTheme = true, uiState = EvaluationPreviewData.listMissing, layout = CriteriaTreeLayout.Phone)
