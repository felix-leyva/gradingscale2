package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_no_students
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_paste
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import org.jetbrains.compose.resources.stringResource

/** Student rows in list order, or "No students yet". */
internal fun LazyListScope.studentRows(uiState: EvaluationUIState, openMenuStudentId: String?, callbacks: EvaluationCallbacks) {
    if (uiState.students.isEmpty()) {
        item(key = "no-students", contentType = "empty") {
            Text(
                text = stringResource(Res.string.rubric_evaluation_no_students),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }
    }
    items(uiState.students, key = { it.studentId }, contentType = { "student" }) { item ->
        StudentListRow(
            item = item,
            isMenuOpen = openMenuStudentId == item.studentId,
            onOpen = { callbacks.onOpenStudent(item.studentId) },
            onMenuChange = { open -> callbacks.onStudentMenuChange(item.studentId.takeIf { open }) },
            onRename = { callbacks.onRenameStudent(item.studentId) },
            onRemove = { callbacks.onRemoveStudent(item.studentId) },
        )
    }
}

/** Inline add field and the "Paste a list of names" action below the students. */
internal fun LazyListScope.addRows(callbacks: EvaluationCallbacks) {
    item(key = "add", contentType = "add") {
        AddStudentRow(onAdd = callbacks.onAddStudents, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp))
    }
    item(key = "paste", contentType = "paste") {
        TextButton(onClick = callbacks.onPaste, modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(Res.string.rubric_students_paste))
        }
    }
}
