package de.felixlf.gradingscale2.entities.usecases.account

import kotlin.time.Duration

/**
 * What to offer the teacher, null for nothing. Asks the server for the signed-in account; without an answer within
 * [markerPatience] this device's record decides. The caller chooses it, as it knows how long it can keep the teacher waiting.
 */
fun interface GetUnfinishedDeletionUseCase {
    suspend operator fun invoke(markerPatience: Duration): UnfinishedDeletion?
}
