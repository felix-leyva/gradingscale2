package de.felixlf.gradingscale2.entities.usecases.account

/** What to offer the teacher, null for nothing. Asks the server for the signed-in account; without an answer this device's record decides. */
fun interface GetUnfinishedDeletionUseCase {
    suspend operator fun invoke(): UnfinishedDeletion?
}
