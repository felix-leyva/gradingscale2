package de.felixlf.gradingscale2.entities.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Repositories retry transient read errors forever; a write must not wait forever on the read it is based on. */
internal object ReadCap {
    const val TIMEOUT_MILLIS: Long = 5_000L

    /** First value of [source], or null when none arrives within [TIMEOUT_MILLIS]. */
    suspend fun <T> firstOf(source: Flow<T>): T? = withTimeoutOrNull(TIMEOUT_MILLIS) { source.first() }
}
