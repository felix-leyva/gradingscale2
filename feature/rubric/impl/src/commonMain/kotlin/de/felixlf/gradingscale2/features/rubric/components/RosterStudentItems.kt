package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import kotlinx.collections.immutable.ImmutableList

private const val STUDENT_CONTENT_TYPE = "student"

/**
 * The students of a roster as lazy items keyed by their id: members, then "No longer in 9b" and the students who left the
 * class. [students] come in RosterOrder, so the leavers are already one block at the end.
 */
internal fun LazyListScope.rosterStudentItems(
    students: ImmutableList<StudentStatusItem>,
    className: String,
    row: @Composable (item: StudentStatusItem) -> Unit,
) {
    val (leavers, members) = students.partition { it.hasLeftClass }
    items(members, key = { it.studentId }, contentType = { STUDENT_CONTENT_TYPE }) { row(it) }
    if (leavers.isNotEmpty()) {
        item(key = "left-class-header", contentType = "section-header") { RosterSectionHeader(className) }
        items(leavers, key = { it.studentId }, contentType = { STUDENT_CONTENT_TYPE }) { row(it) }
    }
}
