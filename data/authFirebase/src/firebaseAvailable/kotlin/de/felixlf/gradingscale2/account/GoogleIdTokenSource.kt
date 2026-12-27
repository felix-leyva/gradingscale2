package de.felixlf.gradingscale2.account

import arrow.core.Either

/** Shows Google's dialog. Null in the gateway of a platform or build without Google. */
internal fun interface GoogleIdTokenSource {
    suspend fun ask(): Either<SdkFailure, GoogleIdToken>
}
