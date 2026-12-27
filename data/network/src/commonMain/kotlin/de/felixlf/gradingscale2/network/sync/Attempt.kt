package de.felixlf.gradingscale2.network.sync

import arrow.core.Either
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.cancellation.CancellationException

/**
 * `null` when the request failed. The failure is dropped on purpose: exception texts can quote the URL with the token.
 * A cancellation which is not the caller's own, as some engines raise on a timeout, is a failure too.
 */
internal suspend fun <T : Any> attempt(request: suspend () -> T): T? = try {
    Either.catch { request() }.getOrNull()
} catch (_: CancellationException) {
    currentCoroutineContext().ensureActive()
    null
}
