package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** Global student records (§5.1). Writes return None on invalid input or storage failure, like the rubric DAOs. */
interface StudentDao {
    /** Storage order (insertion); sorting by name is a use-case concern (German collation, §5.1). */
    fun getAllStudents(): Flow<ImmutableList<Student>>

    fun getStudentById(id: String): Flow<Student?>

    /**
     * Batch, one transaction: a pasted list (#19/#21) creates all its students or none. Blank or duplicate ids → None.
     * Existing ids are renamed in place, keeping their memberships, rosters and grades.
     */
    suspend fun upsertStudents(students: Collection<Student>): Option<Unit>

    /**
     * Removes the student from every class and roster and deletes their grades (§5.1). None when the id is unknown.
     * Dependent rows are deleted explicitly so every grade, roster and class observer re-emits.
     */
    suspend fun deleteStudent(studentId: String): Option<Unit>
}
