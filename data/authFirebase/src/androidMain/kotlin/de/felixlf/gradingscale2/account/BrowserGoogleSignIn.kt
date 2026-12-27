package de.felixlf.gradingscale2.account

import android.app.Activity
import arrow.core.Either

/**
 * Google's page in a browser tab, which is asked for the email only; Android's own Google dialog always adds name and
 * picture (#279). [open] and [reopen] are seams, because the SDK needs a device.
 */
internal class BrowserGoogleSignIn(
    private val foreground: ForegroundActivity,
    private val open: suspend (Activity) -> Either<SdkFailure, Unit>,
    private val reopen: suspend (Activity) -> Either<SdkFailure, Unit>,
) : GoogleSignIn {
    override suspend fun signIn(): Either<SdkFailure, Unit> = foreground.showDialog(open)

    override suspend fun reauthenticate(): Either<SdkFailure, Unit> = foreground.showDialog(reopen)
}
