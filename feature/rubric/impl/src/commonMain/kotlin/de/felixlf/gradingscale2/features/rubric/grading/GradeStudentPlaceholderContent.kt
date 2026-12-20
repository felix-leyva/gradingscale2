package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_back_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_placeholder
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_student_missing
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.EvaluationTopBar
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import org.jetbrains.compose.resources.stringResource

private val MAX_CONTENT_WIDTH = 840.dp

/**
 * Minimal grading destination (OQ-7 A): back ("Back to evaluations", board 06), evaluation name and the student below
 * it, and one centred line. #22 (phone) and #23 (desktop) replace this body behind the same route; the picker and
 * Previous / Next are theirs. Same layout on phone and desktop, apart from the header size.
 */
@Composable
internal fun GradeStudentPlaceholderContent(
    uiState: GradeStudentUIState,
    layout: CriteriaTreeLayout,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showsEvaluation = !uiState.isLoading && !uiState.isMissing
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            EvaluationTopBar(
                title = uiState.evaluationName.takeIf { showsEvaluation },
                subtitle = uiState.studentName.takeIf { showsEvaluation },
                backContentDescription = stringResource(Res.string.rubric_grading_back_cd),
                onBack = onBack,
                layout = layout,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (uiState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                Text(
                    text = stringResource(bodyText(uiState)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).widthIn(max = MAX_CONTENT_WIDTH).padding(32.dp),
                )
            }
        }
    }
}

private fun bodyText(uiState: GradeStudentUIState) = when {
    uiState.isMissing -> Res.string.rubric_grading_missing
    uiState.studentName == null -> Res.string.rubric_grading_student_missing
    else -> Res.string.rubric_grading_placeholder
}

@Composable
private fun GradeStudentPlaceholderPreview(darkTheme: Boolean, uiState: GradeStudentUIState, layout: CriteriaTreeLayout) =
    AppTheme(darkTheme = darkTheme) {
        GradeStudentPlaceholderContent(uiState = uiState, layout = layout, onBack = {})
    }

@FormFactorPreviews
@Composable
private fun GradeStudentPlaceholderLoadedPreview() =
    GradeStudentPlaceholderPreview(darkTheme = false, uiState = EvaluationPreviewData.grading, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPlaceholderLoadedDarkPreview() =
    GradeStudentPlaceholderPreview(darkTheme = true, uiState = EvaluationPreviewData.grading, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPlaceholderEvaluationMissingPreview() = GradeStudentPlaceholderPreview(
    darkTheme = false,
    uiState = GradeStudentUIState(isLoading = false, isMissing = true),
    layout = CriteriaTreeLayout.Phone,
)

@Preview(widthDp = 1440, heightDp = 900)
@Composable
private fun GradeStudentPlaceholderStudentMissingDesktopPreview() = GradeStudentPlaceholderPreview(
    darkTheme = true,
    uiState = EvaluationPreviewData.grading.copy(studentName = null),
    layout = CriteriaTreeLayout.Desktop,
)
