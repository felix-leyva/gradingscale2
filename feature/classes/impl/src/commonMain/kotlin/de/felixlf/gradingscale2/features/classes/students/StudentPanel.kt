package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_panel_hint
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/**
 * The desktop side panel (board 65): the open student, a progress mark while their details load (never the previous
 * student's), or the hint "Choose a student to see their classes and grades." (OQ-9 A: nothing is selected for you).
 */
@Composable
internal fun StudentPanel(
    uiState: AllStudentsUIState,
    isAddToExpanded: Boolean,
    onToggleAddTo: () -> Unit,
    onCommand: (AllStudentsCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        val selected = uiState.selected
        when {
            selected != null -> key(selected.studentId) {
                StudentDetailsContent(
                    student = selected,
                    layout = AdaptiveLayout.Desktop,
                    isAddToExpanded = isAddToExpanded,
                    onToggleAddTo = onToggleAddTo,
                    onCommand = onCommand,
                )
            }
            uiState.selectedStudentId != null -> Box(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            else -> Text(
                text = stringResource(Res.string.classes_panel_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}

@Composable
private fun StudentPanelPreview(darkTheme: Boolean, uiState: AllStudentsUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        StudentPanel(uiState = uiState, isAddToExpanded = false, onToggleAddTo = {}, onCommand = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 420, heightDp = 700)
@Composable
private fun StudentPanelLenaPreview() = StudentPanelPreview(darkTheme = false, uiState = StudentsPreviewData.lenaOpen)

@Preview(widthDp = 420)
@Composable
private fun StudentPanelHintDarkPreview() = StudentPanelPreview(darkTheme = true, uiState = StudentsPreviewData.allStudents)

@Preview(widthDp = 420)
@Composable
private fun StudentPanelLoadingPreview() = StudentPanelPreview(darkTheme = false, uiState = StudentsPreviewData.loadingStudent)
