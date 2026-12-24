package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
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
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_missing
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.PhoneForm
import de.felixlf.gradingscale2.features.rubric.components.currentPhoneForm
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

private val MAX_CONTENT_WIDTH = 840.dp
private const val CONTEXT_KEY = "context"

/**
 * Stateless evaluation screen (no board; header and footer follow the editor, rows follow boards 03 / 06).
 * Its own Scaffold puts the app's single snackbar host above the phone footer with the grading button; on desktop the button
 * moves into the header, like "Use for an evaluation" on board 07. [showsSnackbars] is off while a window shows them.
 * With large text on a phone and in every low window, title and button shrink, and what the title leaves out is the first
 * item of the list: long names would leave no room for the students.
 */
@Composable
internal fun EvaluationContent(
    uiState: EvaluationUIState,
    layout: CriteriaTreeLayout,
    callbacks: EvaluationCallbacks,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    showsSnackbars: Boolean = true,
) {
    val showsBody = !uiState.isLoading && !uiState.isMissing
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    val phoneForm = currentPhoneForm()
    val form = if (isDesktop && phoneForm != PhoneForm.CompactLow) PhoneForm.Normal else phoneForm
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { EvaluationHeader(uiState, layout, showsBody, callbacks, form) },
        bottomBar = {
            if (showsBody && !isDesktop && uiState.showsGradingButton) EvaluationFooter(uiState, callbacks.onStartGrading, form = form)
        },
        snackbarHost = { if (showsSnackbars) SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                uiState.isMissing -> Text(
                    text = stringResource(Res.string.rubric_grading_missing),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
                else -> LazyColumn(
                    modifier = Modifier.align(Alignment.TopCenter).widthIn(max = MAX_CONTENT_WIDTH),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 24.dp),
                ) {
                    // Always there, empty in the normal form, as in grading: a list at its top stays there when the phone is turned.
                    item(key = CONTEXT_KEY, contentType = CONTEXT_KEY) { if (form.isCompact) EvaluationContextItem(uiState) }
                    rosterRows(uiState, callbacks)
                }
            }
        }
    }
}

@Composable
private fun EvaluationContentPreview(darkTheme: Boolean, uiState: EvaluationUIState, layout: CriteriaTreeLayout) =
    AppTheme(darkTheme = darkTheme) {
        EvaluationContent(
            uiState = uiState,
            layout = layout,
            callbacks = EvaluationCallbacks(),
            snackbarHostState = remember { SnackbarHostState() },
        )
    }

@FormFactorPreviews
@Composable
private fun EvaluationContentStudentsPreview() =
    EvaluationContentPreview(darkTheme = false, uiState = EvaluationPreviewData.evaluation(), layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationContentStudentsDarkPreview() =
    EvaluationContentPreview(darkTheme = true, uiState = EvaluationPreviewData.evaluation(), layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 320, heightDp = 780, fontScale = 2f)
@Composable
private fun EvaluationContentLeaversHugeFontPreview() =
    EvaluationContentPreview(darkTheme = false, uiState = EvaluationPreviewData.withLeavers(), layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationContentLeaversDarkPreview() =
    EvaluationContentPreview(darkTheme = true, uiState = EvaluationPreviewData.withLeavers(), layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 1440, heightDp = 900)
@Composable
private fun EvaluationContentDesktopPreview() =
    EvaluationContentPreview(darkTheme = false, uiState = EvaluationPreviewData.evaluation(), layout = CriteriaTreeLayout.Desktop)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationContentEmptyNameMissingPreview() = EvaluationContentPreview(
    darkTheme = false,
    uiState = EvaluationPreviewData.evaluation(name = "", students = persistentListOf()),
    layout = CriteriaTreeLayout.Phone,
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationContentUnavailablePreview() =
    EvaluationContentPreview(darkTheme = false, uiState = EvaluationPreviewData.unavailable, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EvaluationContentMissingDarkPreview() =
    EvaluationContentPreview(darkTheme = true, uiState = EvaluationPreviewData.evaluationMissing, layout = CriteriaTreeLayout.Phone)
