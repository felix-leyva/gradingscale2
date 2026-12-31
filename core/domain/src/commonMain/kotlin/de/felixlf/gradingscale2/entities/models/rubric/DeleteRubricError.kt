package de.felixlf.gradingscale2.entities.models.rubric

/** Why a rubric was not deleted. Nothing was written then. */
sealed interface DeleteRubricError {
    /** The teacher deletes these evaluations first; the app never takes grades along (#399). */
    data class UsedByEvaluations(val evaluationCount: Int) : DeleteRubricError

    data object WriteFailed : DeleteRubricError
}
