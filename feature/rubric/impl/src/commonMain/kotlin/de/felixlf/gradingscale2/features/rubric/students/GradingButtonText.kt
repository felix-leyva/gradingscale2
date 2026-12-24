package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_continue_with
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_start_grading
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.PhoneForm
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * "Continue with Jonas Weber" once something is graded, else "Start grading": the words of the list. A very long name is
 * cut after two lines (one in a low window), so the button never takes the room of the students; screen readers get all of it.
 */
@Composable
internal fun GradingButtonText(uiState: EvaluationUIState, form: PhoneForm) {
    val nextStudent = uiState.nextStudent
    Text(
        text = if (uiState.isStarted && nextStudent != null) {
            stringResource(Res.string.rubric_evaluation_continue_with, nameOrMissing(nextStudent.name))
        } else {
            stringResource(Res.string.rubric_students_start_grading)
        },
        textAlign = TextAlign.Center,
        maxLines = if (form == PhoneForm.CompactLow) 1 else 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Preview
@Composable
private fun GradingButtonTextPreview() = AppTheme {
    Surface {
        Column {
            listOf(EvaluationPreviewData.evaluation(), EvaluationPreviewData.evaluation(students = persistentListOf()))
                .forEach { GradingButtonText(it, PhoneForm.Normal) }
        }
    }
}
