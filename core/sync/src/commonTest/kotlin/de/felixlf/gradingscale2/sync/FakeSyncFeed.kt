package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.FirstSyncMarks
import de.felixlf.gradingscale2.entities.sync.store.SetupCount
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.entities.sync.store.SyncQueue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart

class FakeSyncFeed : SyncFeed {
    val owner = MutableStateFlow(SyncOwner(uid = null, deviceId = null))
    val queue = MutableStateFlow(SyncQueue(waiting = 0, newestEntry = 0))

    /** How often the queue throws when it is asked for. */
    var failuresLeft = 0

    /** Whether the queue throws with its next change. */
    var failsOnNextChange = false

    val marks = MutableStateFlow(FirstSyncMarks(hasEpoch = false, isDone = false))

    override fun owner(): Flow<SyncOwner> = owner

    override fun firstSync(): Flow<FirstSyncMarks> = marks

    val counts = MutableStateFlow<ImmutableList<SetupCount>>(persistentListOf())

    override fun setupCounts(): Flow<ImmutableList<SetupCount>> = counts

    override fun sendWrites(): Flow<Unit> = queue.map { }

    override fun queue(): Flow<SyncQueue> = queue
        .onStart { check(failuresLeft-- <= 0) { "The feed failed at the start" } }
        .onEach {
            if (failsOnNextChange) {
                failsOnNextChange = false
                error("The feed failed later")
            }
        }
}
