package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_criteria
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_student_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_unavailable
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The one centred line of every non-grading state (deleted evaluation, missing rubric or scale, unknown student, no
 * criteria), shared by the phone (#22) and desktop (#23) layouts so both say the same.
 */
@Composable
internal fun GradingStateMessage(uiState: GradeStudentUIState, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(messageFor(uiState)),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier.padding(32.dp),
    )
}

private fun messageFor(uiState: GradeStudentUIState): StringResource = when {
    uiState.isMissing -> Res.string.rubric_grading_missing
    uiState.isUnavailable -> Res.string.rubric_grading_unavailable
    uiState.studentName == null -> Res.string.rubric_grading_student_missing
    else -> Res.string.rubric_grading_no_criteria
}

@Composable
private fun GradingStateMessagesPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                GradeStudentUIState(isLoading = false, isMissing = true),
                GradingPreviewData.unavailable,
                GradingPreviewData.studentMissing,
                GradingPreviewData.noCriteria,
            ).forEach { GradingStateMessage(uiState = it) }
        }
    }
}

@Preview(widthDp = 600)
@Composable
private fun GradingStateMessageLightPreview() = GradingStateMessagesPreview(darkTheme = false)

@Preview(widthDp = 600)
@Composable
private fun GradingStateMessageDarkPreview() = GradingStateMessagesPreview(darkTheme = true)
