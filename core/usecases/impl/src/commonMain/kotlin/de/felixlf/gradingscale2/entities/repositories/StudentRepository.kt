package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** Global students (§5.1); the SSOT for the class/student use cases and the interim evaluation bridge. */
internal interface StudentRepository {
    fun getAllStudents(): Flow<ImmutableList<Student>>

    fun getStudentById(id: String): Flow<Student?>

    suspend fun upsertStudents(students: Collection<Student>): Option<Unit>

    /** Some(what was deleted) so the delete can be undone with [restoreStudent]; None when unknown or failed. */
    suspend fun deleteStudent(studentId: String): Option<DeletedStudent>

    suspend fun restoreStudent(deleted: DeletedStudent): Option<Unit>
}
