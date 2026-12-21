package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation

/**
 * Identity checks shared by the SQL and KStore backends. The roster is derived from the class, so only the evaluation
 * id and its class link are checked here (student ids are checked by SchoolClassStructureValidator).
 */
internal object EvaluationStructureValidator {
    fun isValid(evaluation: Evaluation): Boolean = evaluation.id.isNotBlank() && evaluation.classId.isNotBlank()
}
