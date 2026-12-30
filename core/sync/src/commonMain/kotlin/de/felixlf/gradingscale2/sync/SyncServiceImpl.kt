package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.ServerCopy
import de.felixlf.gradingscale2.entities.sync.SyncActivity
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.entities.sync.store.SyncQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.minutes

private val OFF = SyncStatus(SyncPhase.Off, waitingChanges = 0)

/** A failure after this long has nothing to do with the one before, so the waits begin small again. */
private val STEADY = 5.minutes

/** At most one [SyncWorker], for the account that [SyncPermit] allows. It ends before the one of another account begins. */
internal class SyncServiceImpl(
    private val parts: SyncParts,
    scope: CoroutineScope,
    ownEntry: OwnDeviceEntry,
    private val lineOf: (SyncPermit.Run) -> AccountLine,
) : SyncService {
    private val mutableStatus = MutableStateFlow(OFF)
    private val confirmation = EmailConfirmation(parts.accounts, parts.visibility)
    private val entryWithdrawal = OwnEntryWithdrawal(parts.feed, parts.server, ownEntry)
    private val serverCopyCheck = ServerCopyCheck(parts)
    private val oldCopyCheck = OldCopyCheck(parts.store, parts.installationId, parts.newDeviceId)
    private val record = ActivityRecord(parts.clock)
    private val syncNowRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Lazy, because a job can be started only once, by whichever thread. */
    private val job = scope.launch(start = CoroutineStart.LAZY) { keepFollowing() }

    override val status: StateFlow<SyncStatus> = mutableStatus.asStateFlow()

    override val activity: StateFlow<SyncActivity> = record.activity

    override fun start() {
        job.start()
    }

    override fun syncNow() {
        syncNowRequests.tryEmit(Unit)
    }

    override suspend fun checkServerCopy(): ServerCopy = serverCopyCheck.ask()

    override suspend fun <T> withoutDeviceEntry(signOut: suspend () -> T): T = entryWithdrawal.during(signOut)

    /**
     * Whatever throws outside of a round is a bug too, and sync goes on after a wait, like after a round that failed. The same
     * wait if nobody can say yet whose data this is. The status stays [OFF] then: no account is being synced.
     */
    private suspend fun keepFollowing() {
        var failuresInARow = 0
        while (true) {
            val start = parts.timeSource.markNow()
            attempt("Sync") { if (oldCopyCheck.pass()) followPermit() }
            record.onRunning(false)
            failuresInARow = if (start.elapsedNow() >= STEADY) 1 else failuresInARow + 1
            mutableStatus.update { if (it.phase == SyncPhase.Off) it else it.copy(phase = SyncPhase.Syncing) }
            val wait = waitAfter(RoundResult.TryLater, failuresInARow, StreamHealth.Down, isVisible = true)
            withTimeoutOrNull(wait) { syncNowRequests.first() }
        }
    }

    private suspend fun followPermit() = combine(isDeletionPending(), owner(), parts.accounts.session, SyncPermit::of)
        .distinctUntilChanged()
        .collectLatest { permit ->
            record.onPermit(permit)
            when (permit) {
                SyncPermit.Off -> mutableStatus.value = OFF
                is SyncPermit.Blocked -> showBlocked(permit.reason)
                is SyncPermit.Run -> work(lineOf(permit))
            }
        }

    /** The number goes on, because the teacher should know what is only on this device. */
    private suspend fun showBlocked(reason: SyncPause) = coroutineScope {
        if (reason == SyncPause.EMAIL_NOT_CONFIRMED) launch { confirmation.keepAsking(syncNowRequests) }
        queue().collect { mutableStatus.value = SyncStatus(SyncPhase.Paused(reason), it.waiting) }
    }

    private suspend fun work(line: AccountLine) = coroutineScope {
        val queue = queue().stateIn(this)
        val signals = WorkerSignals(
            starts = merge(syncNowRequests, parts.connection.signals().withoutStrayCancellation()),
            doorbell = line.doorbell.withoutStrayCancellation(),
            newestEntry = queue.map { it.newestEntry }.stateIn(this),
            visibility = parts.visibility,
        )
        val round = ReportingRound(line.round, record::onRoundDone)
        val worker = SyncWorker(round, signals, parts.backgroundTime, parts.timeSource)
        launch {
            combine(worker.progress, queue) { progress, changes ->
                record.onRunning(progress.isRunning)
                SyncStatus(syncPhaseOf(progress.last, changes.waiting), changes.waiting)
            }.collect { mutableStatus.value = it }
        }
        worker.run()
    }

    /** Nothing runs before the record was read, because [combine] waits for each of its flows. */
    private fun isDeletionPending(): Flow<Boolean> =
        parts.deletions.watchDeletionPending(parts.localData)

    private fun owner(): Flow<SyncOwner> = parts.feed.owner().withoutStrayCancellation()

    private fun queue(): Flow<SyncQueue> = parts.feed.queue().withoutStrayCancellation()
}
