package de.felixlf.gradingscale2.entities.sync.store

import kotlinx.coroutines.flow.Flow

/**
 * Observes what [SyncStore] changes. Apart from it, because the engine needs one moment and the worker needs to be woken.
 * Both flows start with the present state and never end.
 */
interface SyncFeed {
    fun owner(): Flow<SyncOwner>

    fun queue(): Flow<SyncQueue>
}
