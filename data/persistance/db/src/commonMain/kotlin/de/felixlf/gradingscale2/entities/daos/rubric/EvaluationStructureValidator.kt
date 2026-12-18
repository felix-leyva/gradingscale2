package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation

/**
 * Student identity checks shared by the SQL and KStore backends: student IDs key grades per evaluation,
 * so blank or duplicated IDs would make grades ambiguous.
 */
internal object EvaluationStructureValidator {
    fun isValid(evaluation: Evaluation): Boolean {
        val studentIds = evaluation.students.map { it.id }
        return studentIds.none { it.isBlank() } && studentIds.toSet().size == studentIds.size
    }
}
