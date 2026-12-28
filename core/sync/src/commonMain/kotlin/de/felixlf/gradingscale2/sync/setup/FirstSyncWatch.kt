package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.sync.withoutStrayCancellation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Data that has its owner: setting up until it was downloaded or pushed to a new account and nothing waits to be sent. The
 * sync service does that; this only watches the database. Refused rows do not hold it back: they are notices.
 */
internal class FirstSyncWatch(
    private val store: SyncStore,
    private val feed: SyncFeed,
    private val outlines: FirstSyncOutlines,
) {
    suspend fun follow(uid: String, show: (SyncSetupState) -> Unit): Unit = coroutineScope {
        launch { endWhenComplete(uid) }
        statesOf(uid).collect { show(it) }
    }

    /** The counts are collected only while setting up: they go over whole tables. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun statesOf(uid: String): Flow<SyncSetupState> {
        val tally = FirstSyncTally(outlines.of(uid))
        return feed.firstSync().withoutStrayCancellation()
            .distinctUntilChanged()
            .flatMapLatest { marks ->
                if (marks.isDone) {
                    flowOf(SyncSetupState.Done)
                } else {
                    feed.setupCounts().withoutStrayCancellation()
                        .map { SyncSetupState.SettingUp(tally.progressOf(marks.hasEpoch, it)) }
                }
            }
    }

    private suspend fun endWhenComplete(uid: String) = combine(
        feed.firstSync().withoutStrayCancellation(),
        feed.queue().withoutStrayCancellation(),
    ) { marks, queue -> marks to queue }
        .collect { (marks, queue) ->
            if (!marks.isDone && marks.hasEpoch && queue.waiting == 0) end(uid)
        }

    /** Checked again in the transaction, because the two flows need not be of one moment. */
    private suspend fun end(uid: String) {
        store.transaction {
            val stored = state.read()
            if (stored.uid == uid && stored.epoch != null && changes.pending().isEmpty() && outbox.batch() == null) {
                state.setFirstSyncDone()
            }
        }
    }
}
