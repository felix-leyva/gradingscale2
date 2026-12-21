package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList

/** What one add changed: the snackbar count ("3 students added to 9b.") and the Undo payload. */
data class AddedClassMembers(
    val classId: String,
    val addedStudentIds: ImmutableList<String>,
    val createdStudents: ImmutableList<Student>,
) {
    val count: Int = addedStudentIds.size
}
