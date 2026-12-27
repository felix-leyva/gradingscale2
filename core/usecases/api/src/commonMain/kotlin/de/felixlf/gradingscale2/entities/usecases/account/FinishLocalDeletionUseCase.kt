package de.felixlf.gradingscale2.entities.usecases.account

/**
 * The last step, on this device, after the account is gone. A removal takes everything that is stored now, also what was made
 * since: call it only for a tap in the window, with counts that were just read, and after closing the screens that could still write.
 */
fun interface FinishLocalDeletionUseCase {
    suspend operator fun invoke(removesLocalData: Boolean): LocalDeletionResult
}
