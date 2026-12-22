package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.features.rubric.evaluations.classText
import de.felixlf.gradingscale2.features.rubric.evaluations.evaluationProgressText
import de.felixlf.gradingscale2.features.rubric.evaluations.leftClassText
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import de.felixlf.gradingscale2.theme.AppTheme

private const val SEPARATOR = " · "

/**
 * Body of the desktop student dropdown (board lines 32–44), previewed on its own because popups do not render
 * headlessly: "CLASS 9B · 2 of 6 students done" ("6 students" while a result is unknown) and one row per student, those
 * who left the class last under "NO LONGER IN 9B".
 */
@Composable
internal fun GradingStudentMenuContent(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstLeaver = uiState.students.firstOrNull { it.hasLeftClass }
    Column(modifier = modifier) {
        Text(
            text = listOfNotNull(classText(uiState.className)?.uppercase(), evaluationProgressText(uiState.studentCount, uiState.doneCount))
                .joinToString(SEPARATOR),
            style = desktopLabelStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 8.dp),
        )
        uiState.students.forEach { item ->
            if (item == firstLeaver) LeftClassLabel(uiState.className)
            GradingStudentMenuRow(
                item = item,
                isCurrent = item.studentId == uiState.studentId,
                onClick = { onCommand(GradeStudentCommand.SelectStudent(item.studentId)) },
            )
        }
    }
}

@Composable
private fun LeftClassLabel(className: String) = Text(
    text = leftClassText(className).uppercase(),
    style = desktopLabelStyle(),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp).semantics { heading() },
)

@Composable
private fun GradingStudentMenuContentPreview(darkTheme: Boolean, uiState: GradeStudentUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        GradingStudentMenuContent(uiState = uiState, onCommand = {}, modifier = Modifier.width(300.dp).padding(vertical = 8.dp))
    }
}

@Preview
@Composable
private fun GradingStudentMenuContentLightPreview() = GradingStudentMenuContentPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.anna,
)

@Preview
@Composable
private fun GradingStudentMenuContentDarkPreview() = GradingStudentMenuContentPreview(
    darkTheme = true,
    uiState = GradingDesktopPreviewData.anna,
)

@Preview
@Composable
private fun GradingStudentMenuContentUnknownStatusPreview() = GradingStudentMenuContentPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.unknownStatuses,
)

@Preview
@Composable
private fun GradingStudentMenuContentUnnamedClassDarkPreview() =
    GradingStudentMenuContentPreview(darkTheme = true, uiState = GradingDesktopPreviewData.anna.copy(className = ""))

@Preview
@Composable
private fun GradingStudentMenuContentLeaversLightPreview() =
    GradingStudentMenuContentPreview(darkTheme = false, uiState = GradingPreviewData.withLeavers)

@Preview
@Composable
private fun GradingStudentMenuContentLeaversUnnamedClassDarkPreview() =
    GradingStudentMenuContentPreview(darkTheme = true, uiState = GradingPreviewData.withLeavers.copy(className = ""))

@Preview(fontScale = 2f)
@Composable
private fun GradingStudentMenuContentLeaversHugeFontPreview() =
    GradingStudentMenuContentPreview(darkTheme = false, uiState = GradingPreviewData.withLeavers)
