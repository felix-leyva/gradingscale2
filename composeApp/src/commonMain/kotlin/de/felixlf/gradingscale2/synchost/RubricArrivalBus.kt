package de.felixlf.gradingscale2.synchost

import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.RubricArrivalReport
import de.felixlf.gradingscale2.entities.sync.RubricArrivals
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** More than the rubrics one pull can be expected to change. A listener that is further behind misses the oldest. */
private const val BUFFER = 64

/**
 * From the sync engine to the open screens. Nothing is replayed, because a screen that opens later reads the new rubric anyway.
 * [arrived] returns at once, so no listener holds the engine up.
 */
internal class RubricArrivalBus : RubricArrivals, RubricArrivalReport {
    private val arrivals = MutableSharedFlow<RubricArrival>(extraBufferCapacity = BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override fun observe(): Flow<RubricArrival> = arrivals.asSharedFlow()

    override fun arrived(arrival: RubricArrival) {
        arrivals.tryEmit(arrival)
    }
}
