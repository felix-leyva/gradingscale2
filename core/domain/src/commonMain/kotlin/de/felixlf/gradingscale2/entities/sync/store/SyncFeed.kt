package de.felixlf.gradingscale2.entities.sync.store

import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * Observes what [SyncStore] changes. Apart from it, because the engine needs one moment and the worker needs to be woken.
 * All flows start with the present state and never end.
 */
interface SyncFeed {
    fun owner(): Flow<SyncOwner>

    fun queue(): Flow<SyncQueue>

    /** Of the present owner; both false without one. */
    fun firstSync(): Flow<FirstSyncMarks>

    /**
     * For the progress of a first sync. A collection without such a row has no entry. It counts over whole tables, so it is
     * collected only while a first sync runs.
     */
    fun setupCounts(): Flow<ImmutableList<SetupCount>>
}
