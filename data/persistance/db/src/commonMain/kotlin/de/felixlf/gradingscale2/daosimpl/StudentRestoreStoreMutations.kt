package de.felixlf.gradingscale2.daosimpl

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.rubric.DeletedRosterEntry
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.StoredEvaluation
import de.felixlf.gradingscale2.store.StoredRosterEntry
import kotlinx.collections.immutable.toPersistentList

/**
 * StudentDao.restoreStudent for the KStore backend: the same five steps as StudentRestoreSql, with the roster rules of
 * RosterStoreMutations and the grade validity rule of CriterionGradeStoreMutations, so both backends restore alike.
 */
internal object StudentRestoreStoreMutations {
    /** None (nothing changes) when the id exists again; parts whose class, evaluation or criterion is gone are skipped. */
    fun restoreStudent(current: RubricStoreData, deleted: DeletedStudent): Option<RubricStoreData> {
        val student = deleted.student
        if (current.students.any { it.id == student.id }) return None
        val withStudent = current.copy(students = current.students.add(student))
        val withRoster = deleted.rosterEntries.fold(withStudent) { data, entry -> appendRosterRow(data, student.id, entry) }
        val withMemberships = deleted.classIds.fold(withRoster) { data, classId -> appendMembership(data, classId, student.id) }
        val withGrades = deleted.grades.fold(withMemberships) { data, grade ->
            CriterionGradeStoreMutations.upsertGrade(data, grade).getOrElse { data }
        }
        return Some(dropUngradedLeaverRows(withGrades, student.id))
    }

    private fun appendRosterRow(current: RubricStoreData, studentId: String, entry: DeletedRosterEntry): RubricStoreData =
        current.copy(
            evaluations = current.evaluations.map { evaluation ->
                if (evaluation.id == entry.evaluationId) {
                    evaluation.copy(roster = evaluation.roster.add(StoredRosterEntry(studentId = studentId, leftClass = entry.leftClass)))
                } else {
                    evaluation
                }
            }.toPersistentList(),
        )

    /** An evaluation created since the delete gets a "Not started" row; rows restored before are kept. */
    private fun appendMembership(current: RubricStoreData, classId: String, studentId: String): RubricStoreData {
        if (current.classes.none { it.id == classId }) return current
        val classes = current.classes.map { schoolClass ->
            if (schoolClass.id == classId) schoolClass.copy(studentIds = schoolClass.studentIds.add(studentId)) else schoolClass
        }
        return RosterStoreMutations.syncClassMembership(
            current = current.copy(classes = classes.toPersistentList()),
            classId = classId,
            addedIds = listOf(studentId),
            removedIds = emptyList(),
        )
    }

    /** Roster = class students ∪ students with ≥ 1 grade (§5.5): a leaver whose grades were all dropped has no row. */
    private fun dropUngradedLeaverRows(current: RubricStoreData, studentId: String): RubricStoreData =
        current.copy(
            evaluations = current.evaluations.map { evaluation ->
                withoutUngradedLeaver(
                    current,
                    evaluation,
                    studentId,
                )
            }.toPersistentList(),
        )

    private fun withoutUngradedLeaver(current: RubricStoreData, evaluation: StoredEvaluation, studentId: String): StoredEvaluation {
        val graded = current.criterionGrades.any { it.evaluationId == evaluation.id && it.studentId == studentId }
        if (graded) return evaluation
        return evaluation.copy(roster = evaluation.roster.removeAll { it.studentId == studentId && it.leftClass })
    }
}
