package de.felixlf.gradingscale2.entities.usecases.classes

/** Why a student was not deleted; the UI maps each variant to its text or the confirmation dialog. */
sealed interface DeleteStudentError {
    /** Unknown student, or a read that timed out: nothing was deleted. */
    data object NotFound : DeleteStudentError

    data class NeedsConfirmation(val gradedEvaluationCount: Int) : DeleteStudentError

    data object WriteFailed : DeleteStudentError
}
