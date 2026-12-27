package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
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
     * Dependent rows are deleted explicitly so every grade, roster and class observer re-emits. What is deleted is read
     * first in the same transaction and returned, so the delete can be undone with [restoreStudent] without data loss.
     * Memberships change here outside the use-case layer's class lock (SchoolClassRepository); that residual race with
     * a concurrent class write is accepted.
     *
     * No name outlives its pupil: the grades that sync has set aside and the notices about this pupil go too. They are not in
     * the result, so [restoreStudent] does not bring them back.
     */
    suspend fun deleteStudent(studentId: String): Option<DeletedStudent>

    /**
     * Undo of [deleteStudent], one transaction, in this order:
     * 1. insert the student (None if the id exists again: nothing written);
     * 2. append each roster row with its leftClass flag in evaluations that still exist;
     * 3. append each membership in classes that still exist, then run the roster add-sync for it (an evaluation created
     *    since gets a "Not started" row; rows from step 2 are kept);
     * 4. re-insert the grades whose evaluation, roster row and leaf criterion still exist;
     * 5. delete this student's leftClass rows that have no grade now (roster = class students ∪ students with ≥ 1
     *    grade, §5.5), e.g. when their only grade was on a criterion removed in between.
     * Skipped parts are dropped silently, like EditedRubricSave.notRestored. Some once step 1 succeeded. Restored rows
     * are appended (OQ-12 B): members are shown A–Z, so their stored position is not kept.
     */
    suspend fun restoreStudent(deleted: DeletedStudent): Option<Unit>
}
