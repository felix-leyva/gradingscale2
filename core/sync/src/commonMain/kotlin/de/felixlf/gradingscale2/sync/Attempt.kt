package de.felixlf.gradingscale2.sync

import arrow.core.None
import arrow.core.Option
import arrow.core.nonFatalOrThrow
import arrow.core.some
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * None if [block] threw, which is a bug: it must not end sync. Only the class name is logged, because a message can quote a
 * row. The cancellation of the caller passes. Any other one, such as a timeout that a part of the engine let out, counts as
 * thrown, or it would end sync without a trace.
 */
internal suspend fun <T> attempt(what: String, block: suspend () -> T): Option<T> = try {
    block().some()
} catch (failure: Throwable) {
    currentCoroutineContext().ensureActive()
    val reported = if (failure is CancellationException) failure else failure.nonFatalOrThrow()
    Napier.e { "$what failed: ${reported::class.simpleName}" }
    None
}
