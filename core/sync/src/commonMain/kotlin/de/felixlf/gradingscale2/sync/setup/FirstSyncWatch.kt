package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncProgress
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.sync.withoutStrayCancellation
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.combine

private val SETTING_UP = SyncSetupState.SettingUp(FirstSyncProgress(SetupDirection.Combine, persistentListOf()))

/**
 * Data that has its owner: setting up until it was downloaded or pushed to a new account and nothing waits to be sent. The
 * sync service does that; this only watches the database. Refused rows do not hold it back: they are notices.
 */
internal class FirstSyncWatch(
    private val store: SyncStore,
    private val feed: SyncFeed,
) {
    suspend fun follow(uid: String, show: (SyncSetupState) -> Unit) = combine(
        feed.firstSync().withoutStrayCancellation(),
        feed.queue().withoutStrayCancellation(),
    ) { marks, queue -> marks to queue }
        .collect { (marks, queue) ->
            show(if (marks.isDone) SyncSetupState.Done else SETTING_UP)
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
