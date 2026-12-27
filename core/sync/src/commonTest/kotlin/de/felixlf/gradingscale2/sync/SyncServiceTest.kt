package de.felixlf.gradingscale2.sync

import arrow.core.None
import arrow.core.Option
import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.entities.sync.store.SyncQueue
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val OFF = SyncStatus(SyncPhase.Off, waitingChanges = 0)

@OptIn(ExperimentalCoroutinesApi::class)
class SyncServiceTest {
    private class ServiceRun(private val scope: TestScope) {
        val feed = FakeSyncFeed()
        val accounts = FakeSessions()
        val visibility = FakeAppVisibility(runsWhileHidden = true)
        val connection = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

        /** The rounds of each permit, in the order in which the service asked for them. */
        val rounds = mutableListOf<ScriptedRound>()
        val permits = mutableListOf<SyncPermit.Run>()
        private val doorbell = MutableSharedFlow<DoorbellSignal>()
        val parts = SyncParts(
            store = NoStore,
            feed = feed,
            server = NoServer,
            accounts = accounts,
            connection = ConnectionReturns { connection },
            visibility = visibility,
            backgroundTime = BackgroundTime { it() },
            appVersion = "1",
            onParked = { _, _ -> },
            newId = { "id" },
            timeSource = scope.testScheduler.timeSource,
        )
        var onNewLine: () -> Unit = {}
        val sut = SyncServiceImpl(parts, scope.backgroundScope) { permit ->
            onNewLine()
            permits += permit
            AccountLine(ScriptedRound { scope.currentTime }.also { rounds += it }, doorbell)
        }

        val status get() = sut.status.value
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

    private object NoStore : SyncStore {
        override suspend fun <T> transaction(block: suspend SyncTransaction.() -> T): Option<T> = None
    }

    private object NoServer : SyncServer {
        override val isConfigured = true

        override fun transport(uid: String, deviceId: String): SyncTransport {
            assertEquals(listOf("a", "device-a"), listOf(uid, deviceId))
            return OfflineTransport
        }
    }

    private object OfflineTransport : SyncTransport {
        override suspend fun push(batch: FrozenBatch) = PushOutcome.NotSent(TransportError.Unreachable)

        override suspend fun meta() = TransportError.Unreachable.left()

        override suspend fun config() = TransportError.Unreachable.left()

        override suspend fun isAccountDeleting() = TransportError.Unreachable.left()

        override suspend fun pull(since: Long, until: Long, limit: Int) = TransportError.Unreachable.left()

        override fun doorbell(): Flow<DoorbellSignal> = MutableSharedFlow()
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
