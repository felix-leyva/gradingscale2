package de.felixlf.gradingscale2.account

import arrow.core.Either

/** Removes the password of the current user, for a platform whose SDK cannot do that. */
internal fun interface PasswordRemoval {
    suspend operator fun invoke(): Either<SdkFailure, Unit>
}
