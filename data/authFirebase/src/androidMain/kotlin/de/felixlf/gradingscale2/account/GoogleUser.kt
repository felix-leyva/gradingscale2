package de.felixlf.gradingscale2.account

import arrow.core.Either

/** The signed-in user, as far as Google's answer concerns it. A seam, because the tests have no Firebase. */
internal interface GoogleUser {
    val uid: String

    suspend fun reauthenticate(token: GoogleIdToken): Either<SdkFailure, Unit>

    suspend fun link(token: GoogleIdToken): Either<SdkFailure, Unit>
}
