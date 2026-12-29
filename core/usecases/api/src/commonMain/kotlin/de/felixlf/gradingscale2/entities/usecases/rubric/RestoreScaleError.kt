package de.felixlf.gradingscale2.entities.usecases.rubric

/** Why [RestoreDeletedScaleUseCase] wrote nothing. */
sealed interface RestoreScaleError {
    /** The rubric is gone, or nobody knows the limits of its scale any more. */
    data object NothingToRestore : RestoreScaleError

    /** The id of the scale or of one of its grades is stored, also if that scale is too damaged to be shown. */
    data object ScaleExists : RestoreScaleError

    data object ReadFailed : RestoreScaleError

    data object WriteFailed : RestoreScaleError
}
