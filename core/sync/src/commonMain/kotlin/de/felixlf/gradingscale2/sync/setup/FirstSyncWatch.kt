package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.sync.BatchBuilder
import de.felixlf.gradingscale2.sync.BatchScope
import de.felixlf.gradingscale2.sync.withoutStrayCancellation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Data that has its owner: setting up until it was downloaded or pushed to a new account and nothing more can be sent. The
 * sync service does that; this only watches the database. Refused rows do not hold it back: they are notices. Nor do the rows
 * which wait for one: they stay pending without an error, so an empty queue would never come.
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

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun endWhenComplete(uid: String) = feed.firstSync().withoutStrayCancellation()
        .distinctUntilChanged()
        .flatMapLatest { marks ->
            if (!marks.isDone) feed.sendWrites().withoutStrayCancellation() else emptyFlow()
        }
        .collect { end(uid) }

    /** Not while a batch is in flight. Without one, what is pending can be sent, or it waits for another row. */
    private suspend fun end(uid: String) {
        store.transaction {
            val stored = state.read()
            val isSettled = stored.uid == uid && outbox.batch() == null && (stored.epoch != null || hasFailedToSend(stored))
            if (isSettled && !canSendMore(checkNotNull(stored.deviceId))) state.setFirstSyncDone()
        }
    }

    /**
     * Without an epoch, whether the engine has tried to send. A take-over leaves every row `PENDING`, and only a send makes one
     * `FAILED`, which begins only while the server has no epoch either: the account is new, and nothing is left to come down.
     * Another device can make the epoch just after. Then only the display is early: the engine pulls those rows all the same.
     * Once its first page is here this no longer holds. Without a failed row it cannot be told from "not sent yet". Asked before
     * [canSendMore], which fails rows itself. Not in a full download either: it has no epoch, but the account may not be new.
     */
    private suspend fun SyncTransaction.hasFailedToSend(stored: SyncState): Boolean =
        stored.resync == null && stored.cursor == 0L && changes.hasFailed()

    /**
     * The same question as the engine's next send, for one row. Like it, this drops entries with nothing to send and fails
     * rows that can never be sent.
     */
    private suspend fun SyncTransaction.canSendMore(deviceId: String): Boolean =
        BatchBuilder(deviceId).build(this, BatchScope(maxRows = 1)).isNotEmpty()
}
