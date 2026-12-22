package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_no_students
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.RosterHeaderRow
import de.felixlf.gradingscale2.features.rubric.components.StudentStatusRow
import org.jetbrains.compose.resources.stringResource

/**
 * "Students of 9b" with "Edit class", then the students in list order (a tap grades that student) or "No students yet".
 * The rows offer no edits: the class owns them.
 */
internal fun LazyListScope.rosterRows(uiState: EvaluationUIState, callbacks: EvaluationCallbacks) {
    item(key = "roster-header", contentType = "roster-header") {
        RosterHeaderRow(className = uiState.className, onEditClass = callbacks.onEditClass)
    }
    if (uiState.students.isEmpty()) {
        item(key = "no-students", contentType = "empty") {
            Text(
                text = stringResource(Res.string.rubric_evaluation_no_students),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
    items(uiState.students, key = { it.studentId }, contentType = { "student" }) { item ->
        StudentStatusRow(item = item, onClick = { callbacks.onOpenStudent(item.studentId) }, modifier = Modifier.fillMaxWidth())
    }
}
