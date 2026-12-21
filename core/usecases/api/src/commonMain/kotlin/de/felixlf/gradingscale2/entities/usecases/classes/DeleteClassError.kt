package de.felixlf.gradingscale2.entities.usecases.classes

/** Why a class was not deleted; the UI maps each variant to its text. */
sealed interface DeleteClassError {
    /** Unknown class, or a read that timed out: nothing was deleted. */
    data object NotFound : DeleteClassError

    data class UsedByEvaluations(val evaluationCount: Int) : DeleteClassError

    data object WriteFailed : DeleteClassError
}
