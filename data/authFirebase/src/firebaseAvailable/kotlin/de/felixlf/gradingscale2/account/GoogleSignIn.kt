package de.felixlf.gradingscale2.account

import arrow.core.Either

/** Google's page of a platform. Null in the gateway of a platform or build without Google. */
internal interface GoogleSignIn {
    suspend fun signIn(): Either<SdkFailure, Unit>

    /** For the current user; the teacher may choose another account on the page, that is a failure. */
    suspend fun reauthenticate(): Either<SdkFailure, Unit>

    /** Connects the chosen Google account to the current user. */
    suspend fun link(): Either<SdkFailure, Unit>
}
