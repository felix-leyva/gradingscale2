package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * One thread at a time: the in-memory JdbcSqliteDriver keeps ONE connection and ONE transaction slot for all threads
 * (StaticConnectionManager). On the multi-threaded Dispatchers.IO a flow's re-query transaction and a write could
 * overlap; the write then ran nested in the read's transaction and its table notification could be lost (the flow
 * never re-emitted → Turbine "No value produced in 3s"). File databases, as in production, use a connection and
 * transaction per thread.
 */
internal object SqlTestDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Unconfined
    override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
    override val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
}
