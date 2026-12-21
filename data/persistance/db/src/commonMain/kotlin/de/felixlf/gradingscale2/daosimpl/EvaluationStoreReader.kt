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
 * class or student rename shows in every evaluation of the next snapshot.
 */
internal object EvaluationStoreReader {
    fun evaluations(data: RubricStoreData, filter: (StoredEvaluation) -> Boolean): ImmutableList<Evaluation> {
        val classNamesById = data.classes.associate { it.id to it.name }
        val studentsById = data.students.associateBy { it.id }
        return data.evaluations.filter(filter).map { stored ->
            Evaluation(
                id = stored.id,
                rubricId = stored.rubricId,
                name = stored.name,
                classId = stored.classId,
                className = classNamesById[stored.classId].orEmpty(),
                students = stored.roster
                    .mapNotNull { entry -> studentsById[entry.studentId]?.let { RosterStudent(it, entry.leftClass) } }
                    .toPersistentList(),
            )
        }.toImmutableList()
    }
}
