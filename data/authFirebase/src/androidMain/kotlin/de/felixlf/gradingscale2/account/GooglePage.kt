package de.felixlf.gradingscale2.account

import arrow.core.Either

/** Google's page, from the tap to a checked token. The Firebase call comes after it, when no Activity is needed any more. */
internal fun interface GooglePage {
    suspend fun ask(): Either<SdkFailure, GoogleIdToken>
}
