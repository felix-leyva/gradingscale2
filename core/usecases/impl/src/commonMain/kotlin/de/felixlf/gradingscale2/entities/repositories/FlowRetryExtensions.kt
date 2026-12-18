package de.felixlf.gradingscale2.entities.repositories

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retryWhen

internal fun <T> Flow<T>.retryTransientErrors(tag: String): Flow<T> =
    retryWhen { cause, attempt ->
        if (cause is CancellationException || cause !is Exception) throw cause
        Napier.e(cause) { "Error observing $tag (attempt $attempt)" }
        val backoffMs = (50L shl attempt.coerceAtMost(7).toInt()).coerceAtMost(5_000L)
        delay(backoffMs)
        true
    }
