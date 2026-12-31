package de.felixlf.gradingscale2.account

import android.app.Activity
import arrow.core.Either
import arrow.core.left
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** As long as on the web and on desktop. */
private val attemptLimit: Duration = 5.minutes

/**
 * Google's page in a browser tab over the app. How the wait ends is only ever read from [pending], so that no order of
 * coroutines can lose a good answer. It always ends: the queue of account calls waits with it, and in split screen the
 * asked Activity may never pause, so that nobody would see the teacher come back.
 */
internal class BrowserGooglePage(
    private val foreground: ForegroundActivity,
    private val pending: PendingGoogleAnswer,
    private val clientId: String,
    private val returnAddress: String,
    /** False without a browser. A seam, because it needs a device. */
    private val openTab: (Activity, address: String) -> Boolean,
) : GooglePage {
    override suspend fun ask(): Either<SdkFailure, GoogleIdToken> {
        val attempt = GoogleAttempt()
        val answer = pending.begin(attempt.state)
        val cancel = { pending.cancel(attempt.state) }
        return try {
            foreground.show(onReturn = cancel) { activity ->
                if (openTab(activity, googleRequest(clientId, returnAddress, attempt))) {
                    tokenOf(answer.endedBy(attemptLimit, cancel), attempt)
                } else {
                    SdkFailure(SdkFailureCodes.BROWSER_NOT_OPENED).left()
                }
            }
        } finally {
            cancel()
        }
    }

    /** The limit does not decide either: an answer which came at the same moment wins. */
    private suspend fun Deferred<GoogleAnswer>.endedBy(limit: Duration, cancel: () -> Unit): GoogleAnswer =
        withTimeoutOrNull(limit) { await() } ?: run {
            cancel()
            await()
        }

    private fun tokenOf(answer: GoogleAnswer, attempt: GoogleAttempt): Either<SdkFailure, GoogleIdToken> = when (answer) {
        is GoogleAnswer.Token ->
            checkedIdToken(answer.idToken, clientId, attempt.nonceHash).map { GoogleIdToken(it, attempt.rawNonce) }

        is GoogleAnswer.Refused ->
            SdkFailure(if (answer.error == "access_denied") "user-cancelled" else "google-refused").left()

        is GoogleAnswer.Cancelled -> SdkFailure(SdkFailureCodes.CANCELLED).left()
    }
}
