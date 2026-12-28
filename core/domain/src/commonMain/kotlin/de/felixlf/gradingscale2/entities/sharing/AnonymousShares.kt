package de.felixlf.gradingscale2.entities.sharing

import arrow.core.Either

/**
 * What this installation shared without an account, to be handed over to the teacher's account (#138). Every request is made
 * with the anonymous session: only the present owner may give an item away.
 */
interface AnonymousShares {
    /**
     * Gives what the anonymous session still owns to [toUid]. An item and its line in the lists change owner in one request, so
     * it always has exactly one. Safe to repeat, which is also how a lost answer is resolved. The caller makes sure that
     * [toUid] is not being deleted: the server would accept it.
     */
    suspend fun handOver(toUid: String): Either<SharingError, HandOverResult>
}
