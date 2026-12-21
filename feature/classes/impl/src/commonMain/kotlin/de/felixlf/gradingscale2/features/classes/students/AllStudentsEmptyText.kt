package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_no_search_match
import de.felixlf.gradingscale2.core.ui.resources.classes_no_students
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** In place of the rows: "No students yet. Add them through a class." or "No student matches “Zoe”." (canvas). */
@Composable
internal fun AllStudentsEmptyText(uiState: AllStudentsUIState, modifier: Modifier = Modifier) {
    Text(
        text = if (uiState.hasNoStudents) {
            stringResource(Res.string.classes_no_students)
        } else {
            stringResource(Res.string.classes_no_search_match, uiState.query.trim())
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Preview(widthDp = 360)
@Composable
private fun AllStudentsEmptyTextPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.background) {
        AllStudentsEmptyText(uiState = StudentsPreviewData.noMatch, modifier = Modifier.padding(16.dp))
    }
}
