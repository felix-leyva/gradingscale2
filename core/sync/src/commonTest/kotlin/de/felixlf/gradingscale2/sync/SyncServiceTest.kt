package de.felixlf.gradingscale2.sync

import arrow.core.None
import arrow.core.Option
import arrow.core.some
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.SyncActivity
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.entities.sync.store.SyncQueue
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val OFF = SyncStatus(SyncPhase.Off, waitingChanges = 0)

@OptIn(ExperimentalCoroutinesApi::class)
class SyncServiceTest {
    private class ServiceRun(private val scope: TestScope, val deletions: FakeDeletionRecord = FakeDeletionRecord()) {
        val removal = FakeRemovalMark()
        val feed = FakeSyncFeed()
        val accounts = FakeSessions()
        val visibility = FakeAppVisibility(runsWhileHidden = true)
        val connection = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

        /** The rounds of each permit, in the order in which the service asked for them. */
        val rounds = mutableListOf<ScriptedRound>()
        val permits = mutableListOf<SyncPermit.Run>()
        private val doorbell = MutableSharedFlow<DoorbellSignal>()
        val store = StartStore(StartStore.OWNED)
        var installation: Option<String> = "here".some()
        val parts = SyncParts(
            store = store,
            feed = feed,
            server = OfflineSyncServer,
            accounts = accounts,
            deletions = deletions,
            localData = removal,
            connection = ConnectionReturns { connection },
            visibility = visibility,
            backgroundTime = BackgroundTime { it() },
            installationId = { installation },
            ownDevice = { error("Only a real round asks") },
            appVersion = "1",
            onParked = { _, _ -> },
            rubricArrivals = {},
            newId = { "id" },
            newDeviceId = { "new-device" },
            timeSource = scope.testScheduler.timeSource,
            clock = object : Clock {
                override fun now() = Instant.fromEpochMilliseconds(scope.currentTime)
            },
        )
        var onNewLine: () -> Unit = {}
        val sut = SyncServiceImpl(parts, scope.backgroundScope, OwnDeviceEntry(parts.ownDevice, parts.clock)) { permit ->
            onNewLine()
            permits += permit
            AccountLine(ScriptedRound { scope.currentTime }.also { rounds += it }, doorbell)
        }

        val status get() = sut.status.value
        val activity get() = sut.activity.value
        val secondsSinceStartOfLastSync get() = activity.lastSynced?.toEpochMilliseconds()?.let { it / 1000 }
        val openStreams get() = doorbell.subscriptionCount.value

        fun own(uid: String?) {
            feed.owner.value = SyncOwner(uid, uid?.let { "device-$it" })
        }

        fun begin() {
            sut.start()
            scope.runCurrent()
        }

        fun pass(duration: Duration) {
            scope.advanceTimeBy(duration)
            scope.runCurrent()
        }
    }

    private fun runSignedIn(check: ServiceRun.() -> Unit) = runTest {
        ServiceRun(this).apply {
            own("a")
            accounts.signIn("a")
            check()
        }
    }

    @Test
    fun nothing_happens_before_the_start_and_starting_twice_gives_one_worker() = runSignedIn {
        sut.syncNow()
        pass(1.minutes)
        assertEquals(0, rounds.size)
        assertEquals(OFF, status)
        begin()
        begin()
        assertEquals(listOf(SyncPermit.Run("a", "device-a")), permits)
        assertEquals(listOf(1.minutes), rounds.single().runs)
        assertEquals(SyncStatus(SyncPhase.Synced, waitingChanges = 0), status)
    }

    /** A copied folder usually arrives signed out. An edit made before the sign-in must count as new, so the check cannot wait. */
    @Test
    fun an_old_copy_is_found_without_a_sign_in_or_with_an_expired_one() = listOf(false, true).forEach { isExpired ->
        runTest {
            ServiceRun(this).apply {
                own("a")
                if (isExpired) accounts.session.value = AccountSession.SignInExpired(null)
                store.stored = StartStore.OWNED.copy(installationId = "elsewhere")
                begin()
                assertEquals(listOf("changes", "reset"), store.log)
                assertEquals("new-device", store.stored.deviceId)
                assertEquals(0, rounds.size)
            }
        }
    }

    /** The Keychain of a locked device. The data is this installation's, so nothing may be written either. */
    @Test
    fun while_the_installation_id_cannot_be_read_nothing_syncs_and_it_is_asked_again() = runSignedIn {
        installation = None
        begin()
        pass(1.minutes)
        assertEquals(0, rounds.size)
        assertEquals(OFF, status)
        assertEquals(emptyList(), store.log)
        installation = "here".some()
        sut.syncNow()
        pass(1.seconds)
        assertEquals(1, rounds.size)
        assertEquals(SyncPhase.Synced, status.phase)
        assertEquals(emptyList(), store.log)
    }

    @Test
    fun without_an_owner_nothing_syncs() = runTest {
        ServiceRun(this).apply {
            accounts.signIn("a")
            begin()
            sut.syncNow()
            pass(30.minutes)
            assertEquals(OFF, status)
            assertEquals(0, rounds.size)
        }
    }

    @Test
    fun the_status_follows_the_round_and_the_queue() = runSignedIn {
        feed.queue.value = SyncQueue(waiting = 2, newestEntry = 7)
        begin()
        assertEquals(SyncStatus(SyncPhase.Syncing, waitingChanges = 2), status)
        feed.queue.value = SyncQueue(waiting = 0, newestEntry = 7)
        pass(Duration.ZERO)
        assertEquals(SyncStatus(SyncPhase.Synced, waitingChanges = 0), status)
        rounds.single().result = RoundResult.Unreachable
        feed.queue.value = SyncQueue(waiting = 1, newestEntry = 8)
        pass(1.5.seconds)
        assertEquals(listOf(0.seconds, 1.5.seconds), rounds.single().runs)
        assertEquals(SyncStatus(SyncPhase.Offline, waitingChanges = 1), status)
        rounds.single().duration = 5.seconds
        rounds.single().result = RoundResult.Done
        sut.syncNow()
        pass(1.seconds)
        assertEquals(SyncPhase.Offline, status.phase, "No flicker while it tries")
        pass(4.seconds)
        assertEquals(SyncPhase.Syncing, status.phase)
    }

    @Test
    fun an_idle_round_stays_synced_and_only_the_activity_tells_of_it() = runSignedIn {
        begin()
        rounds.single().duration = 5.seconds
        pass(1.seconds)
        sut.syncNow()
        pass(1.seconds)
        assertEquals(SyncStatus(SyncPhase.Synced, waitingChanges = 0), status)
        assertEquals(SyncActivity(isRunning = true, lastSynced = Instant.fromEpochMilliseconds(0)), activity)
        pass(5.seconds)
        assertEquals(SyncPhase.Synced, status.phase)
        assertEquals(SyncActivity(isRunning = false, lastSynced = Instant.fromEpochMilliseconds(6_000)), activity)
    }

    @Test
    fun a_round_that_failed_does_not_move_the_time_of_the_last_sync() = runSignedIn {
        begin()
        listOf(RoundResult.Unreachable, RoundResult.TryLater, RoundResult.Paused(SyncPause.WRITING_PAUSED)).forEach { result ->
            rounds.single().result = result
            pass(1.minutes)
            sut.syncNow()
            pass(1.seconds)
            assertEquals(0L, secondsSinceStartOfLastSync, "$result")
        }
    }

    @Test
    fun the_time_of_one_account_is_not_shown_for_another_nor_after_a_sign_out() = runSignedIn {
        begin()
        assertEquals(0L, secondsSinceStartOfLastSync)
        onNewLine = { assertEquals(null, activity.lastSynced) }
        own("b")
        accounts.signIn("b")
        pass(1.seconds)
        assertEquals(2, rounds.size)
        accounts.session.value = AccountSession.SignedOut
        pass(Duration.ZERO)
        assertEquals(SyncActivity(isRunning = false, lastSynced = null), activity)
    }

    @Test
    fun an_expired_sign_in_keeps_the_time_and_no_round_is_running() = runSignedIn {
        begin()
        rounds.single().duration = 1.minutes
        pass(10.seconds)
        sut.syncNow()
        pass(1.seconds)
        assertEquals(true, activity.isRunning)
        accounts.expire("a")
        pass(Duration.ZERO)
        assertEquals(SyncActivity(isRunning = false, lastSynced = Instant.fromEpochMilliseconds(0)), activity)
    }

    @Test
    fun sync_now_and_the_connection_start_a_round() = runSignedIn {
        begin()
        pass(1.seconds)
        sut.syncNow()
        pass(1.seconds)
        connection.tryEmit(Unit)
        pass(1.seconds)
        assertEquals(listOf(0, 1, 2).map { it.seconds }, rounds.single().runs)
    }

    @Test
    fun the_worker_of_one_account_has_ended_before_the_next_begins() = runSignedIn {
        begin()
        rounds.single().duration = 1.minutes
        sut.syncNow()
        pass(1.seconds)
        assertEquals(1, openStreams)
        own("b")
        accounts.signIn("b")
        var streamsAtTheChange = -1
        onNewLine = { streamsAtTheChange = openStreams }
        pass(1.seconds)
        assertEquals(0, streamsAtTheChange)
        assertEquals(1, openStreams)
        assertEquals(listOf("a", "b"), permits.map { it.uid })
        pass(10.minutes)
        assertEquals(2, rounds.first().runs.size)
        assertEquals(1, rounds.first().finishedRuns)
    }

    @Test
    fun signing_out_ends_the_worker() = runSignedIn {
        begin()
        accounts.session.value = AccountSession.SignedOut
        pass(30.minutes)
        assertEquals(OFF, status)
        assertEquals(0, openStreams)
        assertEquals(1, rounds.single().runs.size)
    }

    /** Also the last send of a hidden app, which would need no round. */
    @Test
    fun a_deletion_that_begins_stops_the_running_round_and_closes_the_doorbell() = runSignedIn {
        begin()
        rounds.single().duration = 1.minutes
        sut.syncNow()
        pass(1.seconds)
        assertEquals(1, openStreams)

        deletions.begin("a")
        pass(Duration.ZERO)

        assertEquals(0, openStreams)
        assertEquals(OFF, status)
        visibility.isVisible.value = false
        sut.syncNow()
        connection.tryEmit(Unit)
        feed.queue.value = SyncQueue(waiting = 1, newestEntry = 1)
        pass(30.minutes)
        assertEquals(1, rounds.size)
        assertEquals(1, rounds.single().finishedRuns, "The first one; the second was stopped")
        assertEquals(emptyList(), rounds.single().sends)
    }

    @Test
    fun a_deletion_stops_the_last_send_too() = runSignedIn {
        begin()
        rounds.single().sendDuration = 10.seconds
        visibility.isVisible.value = false
        pass(1.seconds)
        assertEquals(1, rounds.single().sends.size)
        deletions.begin("a")
        pass(1.minutes)
        assertEquals(0, rounds.single().finishedSends)
    }

    /** From the first stage to the last, whoever is signed in; sync begins only when the record is gone. */
    @Test
    fun a_deletion_that_was_begun_before_the_start_keeps_sync_off_until_it_has_ended() = runSignedIn {
        deletions.begin("someone else")
        begin()
        AccountDeletionStage.entries.forEach { stage ->
            deletions.begin("someone else", stage)
            pass(30.minutes)
            assertEquals(OFF, status, "$stage")
        }
        assertEquals(0, rounds.size)
        deletions.store(null)
        pass(Duration.ZERO)
        assertEquals(1, rounds.single().runs.size)
        assertEquals(SyncPhase.Synced, status.phase)
    }

    /** The record stays the same when the data is removed, and only repeats the clear-up from then on. */
    @Test
    fun a_record_that_only_repeats_the_clear_up_does_not_stop_sync() = runSignedIn {
        deletions.begin("someone else", AccountDeletionStage.Local)
        removal.removedFor.value = "a"
        begin()
        pass(30.minutes)
        assertEquals(OFF, status, "The removal of another account says nothing")

        removal.removedFor.value = "someone else"
        pass(Duration.ZERO)

        assertEquals(1, rounds.single().runs.size)
        assertEquals(SyncPhase.Synced, status.phase)
        deletions.begin("a")
        pass(Duration.ZERO)
        assertEquals(OFF, status, "The next deletion stops it again")
    }

    /** Unreadable counts as a deletion, but one failed read must not keep sync off until the next start. */
    @Test
    fun a_record_that_can_be_read_again_starts_sync_again() = runSignedIn {
        begin()
        deletions.failsOnNextRecord = true
        deletions.store(null)
        pass(29.seconds)
        assertEquals(OFF, status)
        assertEquals(1, rounds.size)

        deletions.failsOnNextRecord = false
        pass(1.seconds)

        assertEquals(2, rounds.size)
        assertEquals(SyncPhase.Synced, status.phase)
    }

    /** Reloading the account could disturb the deletion, and the teacher has other questions to answer. */
    @Test
    fun an_unconfirmed_address_is_not_looked_at_during_a_deletion() = runTest {
        ServiceRun(this).apply {
            own("a")
            accounts.signIn("a", isEmailConfirmed = false)
            deletions.begin("a")
            begin()
            sut.syncNow()
            pass(1.minutes)
            assertEquals(0, accounts.reloads)
            assertEquals(OFF, status)
        }
    }

    @Test
    fun nothing_syncs_before_the_record_was_read() = runTest {
        ServiceRun(this, FakeDeletionRecord(isRead = false)).apply {
            own("a")
            accounts.signIn("a")
            begin()
            pass(1.hours)
            assertEquals(0, rounds.size)
            deletions.store(null)
            pass(Duration.ZERO)
            assertEquals(1, rounds.size)
        }
    }

    @Test
    fun a_record_that_cannot_be_read_counts_as_a_deletion() = runSignedIn {
        begin()
        deletions.failsOnNextRecord = true
        deletions.store(null)
        pass(1.hours)
        assertEquals(OFF, status)
        assertEquals(0, openStreams)
        assertEquals(1, rounds.size)
    }

    @Test
    fun a_session_that_changes_without_a_new_permit_leaves_the_worker_alone() = runSignedIn {
        begin()
        accounts.session.value = AccountSession.SignedIn(
            (accounts.session.value as AccountSession.SignedIn).account,
            survivesRestart = false,
        )
        pass(1.seconds)
        assertEquals(1, permits.size)
    }

    @Test
    fun an_expired_sign_in_shows_what_waits_and_goes_on_after_the_next_one() = runSignedIn {
        begin()
        accounts.expire("a")
        feed.queue.value = SyncQueue(waiting = 3, newestEntry = 9)
        pass(30.minutes)
        assertEquals(SyncStatus(SyncPhase.Paused(SyncPause.SIGN_IN_EXPIRED), waitingChanges = 3), status)
        feed.queue.value = SyncQueue(waiting = 4, newestEntry = 10)
        pass(1.seconds)
        assertEquals(4, status.waitingChanges)
        assertEquals(1, rounds.size)
        assertEquals(0, accounts.reloads)
        accounts.signIn("a")
        pass(1.seconds)
        assertEquals(2, rounds.size)
        assertEquals(1, rounds.last().runs.size)
    }

    @Test
    fun an_unconfirmed_address_is_looked_at_again_when_the_app_is_visible_or_asked() = runTest {
        ServiceRun(this).apply {
            own("a")
            accounts.signIn("a", isEmailConfirmed = false)
            begin()
            assertEquals(SyncPhase.Paused(SyncPause.EMAIL_NOT_CONFIRMED), status.phase)
            assertEquals(1, accounts.reloads, "The link may have been opened while the app was closed")
            visibility.isVisible.value = false
            pass(30.minutes)
            assertEquals(1, accounts.reloads)
            visibility.isVisible.value = true
            pass(1.seconds)
            assertEquals(2, accounts.reloads)
            assertEquals(0, rounds.size)
            accounts.isLinkOpened = true
            sut.syncNow()
            pass(1.seconds)
            assertEquals(3, accounts.reloads)
            assertEquals(1, rounds.single().runs.size)
            assertEquals(SyncPhase.Synced, status.phase)
        }
    }

    /** A timeout of the account service would otherwise make the app deaf to the link, until the next start. */
    @Test
    fun a_reload_that_throws_or_lets_a_cancellation_out_is_asked_again() =
        listOf(CancellationException("stray"), IllegalStateException()).forEach { failure ->
            runTest {
                ServiceRun(this).apply {
                    own("a")
                    accounts.signIn("a", isEmailConfirmed = false)
                    accounts.reloadFailure = failure
                    begin()
                    pass(1.seconds)
                    assertEquals(1, accounts.reloads)
                    assertEquals(SyncPhase.Paused(SyncPause.EMAIL_NOT_CONFIRMED), status.phase)
                    accounts.isLinkOpened = true
                    sut.syncNow()
                    pass(1.seconds)
                    assertEquals(2, accounts.reloads)
                    assertEquals(SyncPhase.Synced, status.phase)
                }
            }
        }

    /** Waits 2 and 4 s like after rounds that failed, and leaves the scope of the app alone. */
    @Test
    fun a_feed_that_throws_does_not_end_sync() = runSignedIn {
        feed.failuresLeft = 2
        begin()
        pass(5.seconds)
        assertEquals(0, rounds.sumOf { it.runs.size })
        assertEquals(OFF, status)
        pass(1.seconds)
        assertEquals(listOf(6.seconds), rounds.last().runs)
        assertEquals(SyncPhase.Synced, status.phase)
    }

    @Test
    fun a_feed_that_throws_later_does_not_end_sync_either() = runSignedIn {
        begin()
        feed.failsOnNextChange = true
        feed.queue.value = SyncQueue(waiting = 1, newestEntry = 1)
        pass(1.seconds)
        assertEquals(SyncPhase.Syncing, status.phase, "Synced would be untrue without a worker")
        assertEquals(0, openStreams)
        pass(1.seconds)
        assertEquals(listOf(2.seconds), rounds.last().runs)
    }

    @Test
    fun sync_now_ends_the_wait_after_a_feed_that_threw() = runSignedIn {
        feed.failuresLeft = 1
        begin()
        pass(1.seconds)
        sut.syncNow()
        pass(Duration.ZERO)
        assertEquals(listOf(1.seconds), rounds.last().runs)
    }

    /** 2 s, 4 s, and after five good minutes 2 s again. */
    @Test
    fun a_failure_long_after_the_last_one_waits_only_shortly() = runSignedIn {
        feed.failuresLeft = 2
        begin()
        pass(6.seconds + 5.minutes)
        feed.failsOnNextChange = true
        feed.queue.value = SyncQueue(waiting = 1, newestEntry = 1)
        pass(2.seconds)
        assertEquals(listOf(5.minutes + 8.seconds), rounds.last().runs)
    }

    @Test
    fun the_factory_puts_the_real_round_and_doorbell_together() = runTest {
        val run = ServiceRun(this)
        run.own("a")
        run.accounts.signIn("a")
        val sut = syncService(run.parts, backgroundScope)
        sut.start()
        run.pass(1.seconds)
        assertEquals(SyncStatus(SyncPhase.Offline, waitingChanges = 0), sut.status.value)
        assertTrue(backgroundScope.isActive)
    }
}
