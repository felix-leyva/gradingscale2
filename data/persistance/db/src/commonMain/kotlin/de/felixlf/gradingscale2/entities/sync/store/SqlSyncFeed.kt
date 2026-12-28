package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOne
import app.cash.sqldelight.coroutines.mapToOneOrNull
import de.felixlf.gradingscale2.SyncFeedQueries
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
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

    /** Not compared: what was written is often not in the result. */
    override fun sendWrites(): Flow<Unit> = queries.selectSendTables()
        .asFlow()
        .map { }

    /** Every row which names a collection was written by this app, so none is unknown. */
    override fun setupCounts(): Flow<ImmutableList<SetupCount>> = queries
        .selectSetupCounts { collection, done, waiting ->
            val type = SyncCollectionType.entries.first { it.wireName == collection }
            SetupCount(type, done = done?.toInt() ?: 0, waiting = waiting?.toInt() ?: 0)
        }
        .asFlow()
        .mapToList(dispatcherProvider.io)
        .map { it.toImmutableList() }
        .distinctUntilChanged()

    override fun queue(): Flow<SyncQueue> = queries
        .selectQueue { waiting, newestEntry -> SyncQueue(waiting.toInt(), newestEntry) }
        .asFlow()
        .mapToOne(dispatcherProvider.io)
        .distinctUntilChanged()
}
