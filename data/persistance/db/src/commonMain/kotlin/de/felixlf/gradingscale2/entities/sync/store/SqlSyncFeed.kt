package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOne
import app.cash.sqldelight.coroutines.mapToOneOrNull
import de.felixlf.gradingscale2.SyncFeedQueries
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Only what changed is passed on: a pull writes both tables all the time, and every local save reports `syncable`. */
internal class SqlSyncFeed(
    private val queries: SyncFeedQueries,
    private val dispatcherProvider: DispatcherProvider,
) : SyncFeed {
    /** Without its one row `sync_state` records nothing, so the data belongs to nobody. */
    override fun owner(): Flow<SyncOwner> = queries.selectOwner(::SyncOwner)
        .asFlow()
        .mapToOneOrNull(dispatcherProvider.io)
        .map { it ?: SyncOwner(uid = null, deviceId = null) }
        .distinctUntilChanged()

    override fun firstSync(): Flow<FirstSyncMarks> = queries
        .selectFirstSync { hasEpoch, isDone -> FirstSyncMarks(hasEpoch, isDone != 0L) }
        .asFlow()
        .mapToOneOrNull(dispatcherProvider.io)
        .map { it ?: FirstSyncMarks(hasEpoch = false, isDone = false) }
        .distinctUntilChanged()

    override fun queue(): Flow<SyncQueue> = queries
        .selectQueue { waiting, newestEntry -> SyncQueue(waiting.toInt(), newestEntry) }
        .asFlow()
        .mapToOne(dispatcherProvider.io)
        .distinctUntilChanged()
}
