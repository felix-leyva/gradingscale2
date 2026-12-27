package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option

/**
 * The teacher's own answer "The account is already deleted" to [UnfinishedDeletion.SignInLost]. Nothing else may conclude that
 * without the server's word: a sign-in that ended can also be a changed password. Removes no data; what happens to it is asked next.
 */
fun interface ConfirmAccountGoneUseCase {
    /** None = nothing has changed, also when there is nothing to answer any more. */
    suspend operator fun invoke(): Option<Unit>
}
