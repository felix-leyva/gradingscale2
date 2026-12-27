package de.felixlf.gradingscale2.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/**
 * For every flow that a part gives to the worker. A timeout that the part lets out would end the coroutine that collects it as
 * if it had been cancelled: without a trace, while all others go on without its signals.
 */
internal fun <T> Flow<T>.withoutStrayCancellation(): Flow<T> = catch { failure ->
    currentCoroutineContext().ensureActive()
    throw if (failure is CancellationException) StrayCancellation(failure) else failure
}
