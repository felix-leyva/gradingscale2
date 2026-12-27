package de.felixlf.gradingscale2.entities.usecases.account

/** Only while the server has not begun: asks it again whether the deletion is marked there. */
fun interface CancelDeletionUseCase {
    suspend operator fun invoke(): CancelDeletionResult
}
