package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class SqlAccountDevices(
    private val queries: SyncNoticeQueries,
    private val dispatcherProvider: DispatcherProvider,
) : AccountDevices {
    /** The query looks at `sync_state` too, which every pull writes, so equal lists are held back. */
    override fun observe(): Flow<ImmutableList<AccountDevice>> = queries.selectDevices()
        .asFlow()
        .mapToList(dispatcherProvider.io)
        .map { rows -> rows.map { it.toAccountDevice() }.toImmutableList() }
        .distinctUntilChanged()
}
