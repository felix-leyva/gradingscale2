package de.felixlf.gradingscale2.daosimpl

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.StoredEvaluation
import de.felixlf.gradingscale2.store.StoredRosterEntry
import kotlinx.collections.immutable.toPersistentList

/**
 * Pure roster rules for the KStore backend, identical to RosterSyncSql: every evaluation of a class follows its
 * membership, and removing a member never deletes grades (a graded student stays as a leftClass row).
 */
internal object RosterStoreMutations {
    fun syncClassMembership(
        current: RubricStoreData,
        classId: String,
        addedIds: Collection<String>,
        removedIds: Collection<String>,
    ): RubricStoreData {
        if (addedIds.isEmpty() && removedIds.isEmpty()) return current
        val evaluations = current.evaluations.map { evaluation ->
            if (evaluation.classId != classId) {
                evaluation
            } else {
                addStudents(removeStudents(evaluation, removedIds, current), addedIds)
            }
        }
        return current.copy(evaluations = evaluations.toPersistentList())
    }

    /** The roster starts as the class's current members in class order. */
    fun newEvaluation(evaluation: Evaluation, schoolClass: SchoolClass): StoredEvaluation =
        StoredEvaluation(
            id = evaluation.id,
            rubricId = evaluation.rubricId,
            name = evaluation.name,
            classId = schoolClass.id,
            roster = schoolClass.studentIds.map { StoredRosterEntry(studentId = it) }.toPersistentList(),
        )

    /** Re-added students keep their entry and position ("add back"); new ones are appended. */
    private fun addStudents(evaluation: StoredEvaluation, addedIds: Collection<String>): StoredEvaluation {
        val rejoined = evaluation.roster.map { entry -> if (entry.studentId in addedIds) entry.copy(leftClass = false) else entry }
        val presentIds = rejoined.map { it.studentId }.toSet()
        val appended = addedIds.filterNot { it in presentIds }.map { StoredRosterEntry(studentId = it) }
        return evaluation.copy(roster = (rejoined + appended).toPersistentList())
    }

    private fun removeStudents(
        evaluation: StoredEvaluation,
        removedIds: Collection<String>,
        current: RubricStoreData,
    ): StoredEvaluation {
        val roster = evaluation.roster.mapNotNull { entry ->
            when {
                entry.studentId !in removedIds -> entry
                hasGrades(current, evaluation.id, entry.studentId) -> entry.copy(leftClass = true)
                else -> null
            }
        }
        return evaluation.copy(roster = roster.toPersistentList())
    }

    private fun hasGrades(current: RubricStoreData, evaluationId: String, studentId: String): Boolean =
        current.criterionGrades.any { it.evaluationId == evaluationId && it.studentId == studentId }
}
