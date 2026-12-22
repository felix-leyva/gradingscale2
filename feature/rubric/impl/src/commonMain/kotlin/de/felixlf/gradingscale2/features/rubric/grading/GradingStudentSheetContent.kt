package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.features.rubric.components.StudentStatusRow
import de.felixlf.gradingscale2.features.rubric.components.rosterStudentItems
import de.felixlf.gradingscale2.features.rubric.editor.studentsText
import de.felixlf.gradingscale2.features.rubric.evaluations.classText
import de.felixlf.gradingscale2.features.rubric.evaluations.studentsDoneText
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing

/**
 * Body of the student sheet (board lines 147–168): "Class 9b" (the evaluation name for a class without one), "2 of 6
 * students done", and #21's student rows with the current one in the amber container, those who left the class last under
 * "No longer in 9b". Scrolls for large classes.
 */
@Composable
internal fun GradingStudentSheetContent(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        GradingSheetHeader(
            title = classText(uiState.className) ?: nameOrMissing(uiState.evaluationName),
            meta = uiState.doneCount?.let { studentsDoneText(it, uiState.studentCount) } ?: studentsText(uiState.studentCount),
            onClose = { onCommand(GradeStudentCommand.CloseSheet) },
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            rosterStudentItems(uiState.students, uiState.className) { item ->
                StudentStatusRow(
                    item = item,
                    onClick = { onCommand(GradeStudentCommand.SelectStudent(item.studentId)) },
                    modifier = Modifier.fillMaxWidth(),
                    isCurrent = item.studentId == uiState.studentId,
                )
            }
        }
    }
}

@Composable
private fun GradingStudentSheetPreview(
    darkTheme: Boolean,
    uiState: GradeStudentUIState = GradingPreviewData.lena,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradingStudentSheetContent(uiState = uiState, onCommand = {})
    }
}

@Preview(widthDp = 390, heightDp = 480)
@Composable
private fun GradingStudentSheetLightPreview() = GradingStudentSheetPreview(darkTheme = false)

@Preview(widthDp = 390, heightDp = 480)
@Composable
private fun GradingStudentSheetDarkPreview() = GradingStudentSheetPreview(darkTheme = true)

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun GradingStudentSheetLeaversLightPreview() =
    GradingStudentSheetPreview(darkTheme = false, uiState = GradingPreviewData.withLeavers)

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun GradingStudentSheetLeaversDarkPreview() =
    GradingStudentSheetPreview(darkTheme = true, uiState = GradingPreviewData.withLeavers)

@Preview(widthDp = 320, heightDp = 780, fontScale = 2f)
@Composable
private fun GradingStudentSheetLeaversHugeFontPreview() =
    GradingStudentSheetPreview(darkTheme = false, uiState = GradingPreviewData.withLeavers)
