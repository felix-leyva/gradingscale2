package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left

/**
 * Asks Google for the email only and gives Firebase nothing but the checked token; Android's own Google dialog and
 * Firebase's page always bring name or picture along (#279).
 */
internal class BrowserGoogleSignIn(
    private val page: GooglePage,
    private val signInWith: suspend (GoogleIdToken) -> Either<SdkFailure, Unit>,
    private val currentUser: () -> GoogleUser?,
    /** Asked first, because without a network the tab only shows the browser's own error page. */
    private val isOffline: () -> Boolean,
) : GoogleSignIn {
    override suspend fun signIn(): Either<SdkFailure, Unit> = askOnline().flatMap { signInWith(it) }

    override suspend fun reauthenticate(): Either<SdkFailure, Unit> = asCurrentUser(GoogleUser::reauthenticate)

    override suspend fun link(): Either<SdkFailure, Unit> = asCurrentUser(GoogleUser::link)

    /** The answer is for the user who was there before Google's page opened: for another one nothing is sent. */
    private suspend fun asCurrentUser(
        call: suspend GoogleUser.(GoogleIdToken) -> Either<SdkFailure, Unit>,
    ): Either<SdkFailure, Unit> {
        val uid = currentUser()?.uid ?: return noUser()
        return askOnline().flatMap { token -> currentUser()?.takeIf { it.uid == uid }?.call(token) ?: noUser() }
    }

    private suspend fun askOnline(): Either<SdkFailure, GoogleIdToken> =
        if (isOffline()) SdkFailure("network-request-failed").left() else page.ask()

    private fun noUser(): Either<SdkFailure, Unit> = SdkFailure(SdkFailureCodes.NO_USER).left()
}
