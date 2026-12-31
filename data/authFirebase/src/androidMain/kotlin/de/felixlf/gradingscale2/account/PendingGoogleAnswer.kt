package de.felixlf.gradingscale2.account

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import java.util.concurrent.atomic.AtomicReference

/**
 * The one waiting attempt of this process. Registered before the browser opens, so that no answer can come too early, and
 * ended exactly once, by whoever is first: the answer, the return without one, or the time limit. Shared by
 * [BrowserGooglePage], which waits, and [GoogleReturnActivity], which gets the answer.
 */
internal class PendingGoogleAnswer {
    private class Waiting(val state: String, val answer: CompletableDeferred<GoogleAnswer>)

    private val waiting = AtomicReference<Waiting?>()

    /** An attempt which still waits ends as cancelled. */
    fun begin(state: String): Deferred<GoogleAnswer> {
        val next = Waiting(state, CompletableDeferred())
        waiting.getAndSet(next)?.let { it.answer.complete(GoogleAnswer.Cancelled(it.state)) }
        return next.answer
    }

    /** False for an answer that nobody waits for. */
    fun offer(answer: GoogleAnswer): Boolean {
        val asked = waiting.get()?.takeIf { it.state == answer.state } ?: return false
        // Not kept any longer than needed: it holds the token.
        waiting.compareAndSet(asked, null)
        return asked.answer.complete(answer)
    }

    /** Does nothing if [offer] was first: a good answer is never lost to the Activity's return. */
    fun cancel(state: String) {
        offer(GoogleAnswer.Cancelled(state))
    }
}
