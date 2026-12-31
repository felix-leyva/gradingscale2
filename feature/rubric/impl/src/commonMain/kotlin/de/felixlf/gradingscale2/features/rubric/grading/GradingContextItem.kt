package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing

private val TEXT_MIN_WIDTH = 180.dp

/**
 * What the compact header and result bar leave out, scrolling with the criteria: the whole name if the header cuts it
 * ([showsName]; a name it shows whole is not repeated, #289), the evaluation line, "3 of 6 graded · saved" and
 * previous / next. Without a student only previous / next are left.
 */
@Composable
internal fun GradingContextItem(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
    showsName: Boolean = true,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).widthIn(min = fontScaledSize(TEXT_MIN_WIDTH)).padding(horizontal = 4.dp)) {
            uiState.studentName?.let { studentName ->
                if (showsName) {
                    Text(
                        text = nameOrMissing(studentName),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (studentName.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                }
                ContextLine(gradingContextText(uiState))
            }
            if (uiState.showsGrading) {
                uiState.result?.let {
                    ContextLine(gradingProgressText(it.gradedCount, it.totalCount, uiState.saveStatus, uiState.shownSyncWord))
                }
            }
        }
        StudentSwitchButtons(uiState, onCommand)
    }
}

@Composable
private fun ContextLine(text: String) =
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun GradingContextItemPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(
                GradingPreviewData.lena.copy(studentName = "Maximilian Alexander von Hohenstein-Liebenfels"),
                GradingPreviewData.lenaNotSaved,
                GradingPreviewData.studentMissing,
            ).forEach { GradingContextItem(uiState = it, onCommand = {}) }
        }
    }
}

@Preview(widthDp = 296, fontScale = 2f)
@Composable
private fun GradingContextItemLightPreview() = GradingContextItemPreview(darkTheme = false)

@Preview(widthDp = 296, fontScale = 2f)
@Composable
private fun GradingContextItemDarkPreview() = GradingContextItemPreview(darkTheme = true)

@Preview(widthDp = 616)
@Composable
private fun GradingContextItemLowWindowPreview() = GradingContextItemPreview(darkTheme = false)
