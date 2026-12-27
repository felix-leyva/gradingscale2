package de.felixlf.gradingscale2.entities.usecases.account

/**
 * What can be finished without a question, at every start and opening: ends "keep the data", and clears up after a removal that
 * was committed. Never removes data and never concludes from a missing sign-in that the account is gone. Waits for the
 * restored session, so do not hold a start back for it.
 */
fun interface ResumeDeletionUseCase {
    suspend operator fun invoke()
}
