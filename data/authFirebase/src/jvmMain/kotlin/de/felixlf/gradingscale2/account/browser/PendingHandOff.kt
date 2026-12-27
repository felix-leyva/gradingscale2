package de.felixlf.gradingscale2.account.browser

import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.atomic.AtomicBoolean

/**
 * How one wait for the browser ends. Whoever [claim]s it first decides: the page's answer, a cancel or the timeout.
 * That is why a cancel which comes after the answer changes nothing.
 */
internal class PendingHandOff {
    private val claimed = AtomicBoolean()
    private val outcome = CompletableDeferred<Either<ProviderSignInError, String>>()

    val isClaimed: Boolean get() = claimed.get()

    /** True for exactly one caller, which then must [finish]. */
    fun claim(): Boolean = claimed.compareAndSet(false, true)

    fun finish(result: Either<ProviderSignInError, String>) {
        outcome.complete(result)
    }

    fun end(error: ProviderSignInError) {
        if (claim()) finish(error.left())
    }

    /** The refresh token which the page handed over, or why there is none. */
    suspend fun await(): Either<ProviderSignInError, String> = outcome.await()
}
