package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** Global students (§5.1); the SSOT for #19's class/student use cases and the interim evaluation bridge. */
internal interface StudentRepository {
    fun getAllStudents(): Flow<ImmutableList<Student>>

    fun getStudentById(id: String): Flow<Student?>

    suspend fun upsertStudents(students: Collection<Student>): Option<Unit>

    suspend fun deleteStudent(studentId: String): Option<Unit>
}
