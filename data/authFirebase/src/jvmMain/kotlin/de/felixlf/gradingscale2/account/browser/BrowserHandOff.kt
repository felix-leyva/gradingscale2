package de.felixlf.gradingscale2.account.browser

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URI
import java.security.SecureRandom
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Sign-in through the web app's [page], for desktop which has no Firebase SDK: a listener on this computer, the page in
 * the browser, and the refresh token which the page hands back, encrypted for this attempt only. One wait at a time: a
 * new one cancels the older.
 */
internal class BrowserHandOff(
    private val page: URI,
    private val opener: BrowserOpener,
    private val io: CoroutineDispatcher,
    private val timeout: Duration = 5.minutes,
    private val listen: (HandOffKey, PendingHandOff) -> LoopbackListener = ::LoopbackListener,
) {
    private class Attempt(val pending: PendingHandOff, val address: URI? = null)

    private val random = SecureRandom()
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val current = MutableStateFlow<Attempt?>(null)
    private val published = MutableStateFlow<BrowserSignIn?>(null)

    /** Not null while a wait is open; null again before [refreshToken] returns. */
    val waiting: StateFlow<BrowserSignIn?> = published.asStateFlow()

    /** [isConfirmation] tells the page that the account exists already, so it must not leave a new one behind. */
    suspend fun refreshToken(isConfirmation: Boolean = false): Either<ProviderSignInError, String> {
        val pending = PendingHandOff()
        current.getAndUpdate { Attempt(pending) }?.pending?.end(ProviderSignInError.Cancelled)
        var listener: LoopbackListener? = null
        try {
            // Security software can forbid even a listener on this computer.
            val started = withContext(io) {
                Either.catch { HandOffKey.create(random).also { listener = listen(it, pending) } }
            }
            val key = started.getOrElse { return ProviderSignInError.Failed(AccountError.Unexpected("loopback")).left() }
            val address = addressFor(checkNotNull(listener).port, key, isConfirmation)
            current.update { if (it?.pending === pending) Attempt(pending, address) else it }
            open(pending, address, key.code)
            return await(pending)
        } finally {
            // Ends the attempt also for a cancelled caller, or openAgain would open a page for a closed port.
            pending.end(ProviderSignInError.Cancelled)
            if (current.value?.pending === pending) published.value = null
            withContext(NonCancellable + io) { listener?.close() }
        }
    }

    /** Opens the page of the current wait once more. */
    fun openAgain() {
        val address = current.value?.takeUnless { it.pending.isClaimed }?.address ?: return
        scope.launch { opener.open(address) }
    }

    fun cancel() {
        current.value?.pending?.end(ProviderSignInError.Cancelled)
    }

    private suspend fun open(pending: PendingHandOff, address: URI, code: String) {
        if (pending.isClaimed) return
        published.value = BrowserSignIn(code)
        val isOpen = withContext(io) { opener.open(address) }
        if (!isOpen) pending.end(ProviderSignInError.BrowserNotOpened)
    }

    private suspend fun await(pending: PendingHandOff): Either<ProviderSignInError, String> =
        withTimeoutOrNull(timeout) { pending.await() } ?: run {
            // Does nothing if the answer was accepted just now; then that answer counts.
            pending.end(ProviderSignInError.BrowserTimedOut)
            pending.await()
        }

    /** In the fragment, which the browser does not send to the web server. */
    private fun addressFor(port: Int, key: HandOffKey, isConfirmation: Boolean): URI {
        val purpose = if (isConfirmation) "&confirm=1" else ""
        return URI("$page#port=$port&state=${key.state}&key=${key.publicKey}$purpose")
    }
}
