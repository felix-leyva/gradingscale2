package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation

/**
 * Keeps every roster equal to "class members ∪ graded leavers" (AC-4). Callers run these inside the transaction that
 * changes the membership, so no reader sees a class and a roster that disagree. Removing from a class never deletes
 * grades: a graded student stays as a leftClass row.
 */
internal class RosterSyncSql(
    private val rubricQueries: RubricQueries,
    private val classesQueries: ClassesQueries,
) {
    /** Re-added students keep their row, grades and position ("add back"); new ones are appended. */
    suspend fun addToClassEvaluations(classId: String, studentIds: Collection<String>) {
        studentIds.forEach { studentId ->
            classesQueries.rejoinClassEvaluations(studentId = studentId, classId = classId)
            classesQueries.appendToClassEvaluations(classId = classId, studentId = studentId)
        }
    }

    suspend fun removeFromClassEvaluations(classId: String, studentIds: Collection<String>) {
        studentIds.forEach { studentId ->
            classesQueries.markLeftInClassEvaluations(studentId = studentId, classId = classId)
            classesQueries.deleteUngradedFromClassEvaluations(studentId = studentId, classId = classId)
        }
    }

    /** False (nothing written) when the class is missing; the roster starts as its current members in class order. */
    suspend fun insertEvaluationWithRoster(evaluation: Evaluation): Boolean {
        if (classesQueries.selectClassById(evaluation.classId).awaitAsOneOrNull() == null) return false
        rubricQueries.insertEvaluation(
            id = evaluation.id,
            rubric_id = evaluation.rubricId,
            name = evaluation.name,
            class_id = evaluation.classId,
        )
        classesQueries.insertRosterFromClass(evaluationId = evaluation.id, classId = evaluation.classId)
        return true
    }
}
