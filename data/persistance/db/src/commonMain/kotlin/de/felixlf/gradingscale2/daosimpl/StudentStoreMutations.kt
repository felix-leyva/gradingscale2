package de.felixlf.gradingscale2.daosimpl

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.rubric.SchoolClassStructureValidator
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.RubricStoreData
import kotlinx.collections.immutable.toPersistentList

/** Pure student transforms for the KStore backend, mirroring StudentDaoImpl. */
internal object StudentStoreMutations {
    /** Existing ids are renamed in place (memberships, rosters and grades keep pointing at them); new ones appended. */
    fun upsertStudents(current: RubricStoreData, students: Collection<Student>): Option<RubricStoreData> {
        if (!SchoolClassStructureValidator.hasUniqueNonBlankIds(students.map { it.id })) return None
        val byId = students.associateBy { it.id }
        val renamed = current.students.map { stored -> byId[stored.id] ?: stored }
        val storedIds = current.students.map { it.id }.toSet()
        val added = students.filterNot { it.id in storedIds }
        return Some(current.copy(students = (renamed + added).toPersistentList()))
    }

    /** Removes the student everywhere, grades included (§5.1); None when the id is unknown. */
    fun deleteStudent(current: RubricStoreData, studentId: String): Option<RubricStoreData> {
        if (current.students.none { it.id == studentId }) return None
        return Some(
            current.copy(
                students = current.students.filterNot { it.id == studentId }.toPersistentList(),
                classes = current.classes.map { it.copy(studentIds = it.studentIds.remove(studentId)) }.toPersistentList(),
                evaluations = current.evaluations
                    .map { evaluation -> evaluation.copy(roster = evaluation.roster.removeAll { it.studentId == studentId }) }
                    .toPersistentList(),
                criterionGrades = current.criterionGrades.filterNot { it.studentId == studentId }.toPersistentList(),
            ),
        )
    }
}
