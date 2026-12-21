package de.felixlf.gradingscale2.daosimpl

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.rubric.SchoolClassStructureValidator
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.DeletedRosterEntry
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.StoreUpdate
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** Pure student transforms for the KStore backend, mirroring StudentDaoImpl. */
internal object StudentStoreMutations {
    /** Same order as the SQL snapshot query (primary key), so both backends return equal snapshots. */
    private val gradeKeyOrder: Comparator<CriterionGrade> = compareBy({ it.evaluationId }, { it.criterionId })

    /** Existing ids are renamed in place (memberships, rosters and grades keep pointing at them); new ones appended. */
    fun upsertStudents(current: RubricStoreData, students: Collection<Student>): Option<RubricStoreData> {
        if (!SchoolClassStructureValidator.hasUniqueNonBlankIds(students.map { it.id })) return None
        val byId = students.associateBy { it.id }
        val renamed = current.students.map { stored -> byId[stored.id] ?: stored }
        val storedIds = current.students.map { it.id }.toSet()
        val added = students.filterNot { it.id in storedIds }
        return Some(current.copy(students = (renamed + added).toPersistentList()))
    }

    /** Removes the student everywhere, grades included (§5.1), and returns what was removed; None for an unknown id. */
    fun deleteStudent(current: RubricStoreData, studentId: String): Option<StoreUpdate<DeletedStudent>> {
        val student = current.students.firstOrNull { it.id == studentId } ?: return None
        return Some(StoreUpdate(data = withoutStudent(current, studentId), result = snapshot(current, student)))
    }

    private fun snapshot(current: RubricStoreData, student: Student): DeletedStudent =
        DeletedStudent(
            student = student,
            classIds = current.classes.filter { student.id in it.studentIds }.map { it.id }.toImmutableList(),
            rosterEntries = current.evaluations
                .mapNotNull { evaluation ->
                    evaluation.roster.firstOrNull { it.studentId == student.id }?.let { DeletedRosterEntry(evaluation.id, it.leftClass) }
                }
                .toImmutableList(),
            grades = current.criterionGrades.filter { it.studentId == student.id }.sortedWith(gradeKeyOrder).toImmutableList(),
        )

    private fun withoutStudent(current: RubricStoreData, studentId: String): RubricStoreData =
        current.copy(
            students = current.students.filterNot { it.id == studentId }.toPersistentList(),
            classes = current.classes.map { it.copy(studentIds = it.studentIds.remove(studentId)) }.toPersistentList(),
            evaluations = current.evaluations
                .map { evaluation -> evaluation.copy(roster = evaluation.roster.removeAll { it.studentId == studentId }) }
                .toPersistentList(),
            criterionGrades = current.criterionGrades.filterNot { it.studentId == studentId }.toPersistentList(),
        )
}
