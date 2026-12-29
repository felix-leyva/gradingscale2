package de.felixlf.gradingscale2.account

import android.app.Activity
import arrow.core.Either
import arrow.core.left

/**
 * Google's page in a browser tab, which is asked for the email only; Android's own Google dialog always adds name and
 * picture (#279). [isOffline] is asked first, because the SDK does not say that a missing network is why the page could
 * not open. All four are seams, because they need a device.
 */
internal class BrowserGoogleSignIn(
    private val foreground: ForegroundActivity,
    private val open: suspend (Activity) -> Either<SdkFailure, Unit>,
    private val reopen: suspend (Activity) -> Either<SdkFailure, Unit>,
    private val openToLink: suspend (Activity) -> Either<SdkFailure, Unit>,
    private val isOffline: () -> Boolean,
) : GoogleSignIn {
    override suspend fun signIn(): Either<SdkFailure, Unit> = online(open)

    override suspend fun reauthenticate(): Either<SdkFailure, Unit> = online(reopen)

    override suspend fun link(): Either<SdkFailure, Unit> = online(openToLink)

    private suspend fun online(page: suspend (Activity) -> Either<SdkFailure, Unit>): Either<SdkFailure, Unit> =
        if (isOffline()) SdkFailure("network-request-failed").left() else foreground.showDialog(page)
}
