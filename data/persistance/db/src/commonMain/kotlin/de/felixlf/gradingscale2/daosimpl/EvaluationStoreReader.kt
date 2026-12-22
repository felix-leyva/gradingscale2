package de.felixlf.gradingscale2.daosimpl

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.StoredEvaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/**
 * Joins normalized evaluations with their class and student names, like the SQL backend's evaluation queries, so a
 * class or student rename shows in every evaluation of the next snapshot. The roster is in the order of the student
 * list (oldest first), also like the SQL backend.
 */
internal object EvaluationStoreReader {
    fun evaluations(data: RubricStoreData, filter: (StoredEvaluation) -> Boolean): ImmutableList<Evaluation> {
        val classNamesById = data.classes.associate { it.id to it.name }
        return data.evaluations.filter(filter).map { stored ->
            val entriesByStudentId = stored.roster.associateBy { it.studentId }
            Evaluation(
                id = stored.id,
                rubricId = stored.rubricId,
                name = stored.name,
                classId = stored.classId,
                className = classNamesById[stored.classId].orEmpty(),
                students = data.students
                    .mapNotNull { student -> entriesByStudentId[student.id]?.let { RosterStudent(student, it.leftClass) } }
                    .toPersistentList(),
            )
        }.toImmutableList()
    }
}
