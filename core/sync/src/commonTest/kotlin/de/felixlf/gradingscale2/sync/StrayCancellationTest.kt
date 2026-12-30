package de.felixlf.gradingscale2.sync

import arrow.core.some
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.entities.sync.store.SyncQueue
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** A part that lets a timeout out of its flow must not leave a worker that is deaf to it: sync starts anew, as after a crash. */
@OptIn(ExperimentalCoroutinesApi::class)
class StrayCancellationTest {
    private enum class Part { Owner, Queue, Doorbell, Connection }

    private class LeakingRun(private val scope: TestScope) {
        private val feed = FakeSyncFeed().apply { owner.value = SyncOwner("a", "device-a") }
        private val doorbell = MutableSharedFlow<DoorbellSignal>(extraBufferCapacity = 1)
        private val connection = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        private val rounds = mutableListOf<ScriptedRound>()

        /** Lets a timeout out with its next signal, once. */
        var leaking: Part? = null
        val leakingFeed = object : SyncFeed {
            override fun owner(): Flow<SyncOwner> = feed.owner.leakingAs(Part.Owner)

            override fun queue(): Flow<SyncQueue> = feed.queue.leakingAs(Part.Queue)

            override fun firstSync() = feed.firstSync()

            override fun setupCounts() = feed.setupCounts()

            override fun sendWrites() = feed.sendWrites()
        }
        private val parts = SyncParts(
            store = StartStore(StartStore.OWNED),
            feed = leakingFeed,
            server = OfflineSyncServer,
            accounts = FakeSessions().apply { signIn("a") },
            deletions = FakeDeletionRecord(),
            localData = FakeRemovalMark(),
            connection = ConnectionReturns { connection.leakingAs(Part.Connection) },
            visibility = FakeAppVisibility(runsWhileHidden = true),
            backgroundTime = BackgroundTime { it() },
            installationId = { "here".some() },
            ownDevice = { error("Only a real round asks") },
            appVersion = "1",
            onParked = { _, _ -> },
            rubricArrivals = {},
            newId = { "id" },
            newDeviceId = { error("No copy") },
            timeSource = scope.testScheduler.timeSource,
            clock = Clock.System,
        )
        private val sut = SyncServiceImpl(parts, scope.backgroundScope, OwnDeviceEntry(parts.ownDevice, parts.clock)) {
            AccountLine(ScriptedRound { scope.currentTime }.also { rounds += it }, doorbell.leakingAs(Part.Doorbell))
        }
        val phase get() = sut.status.value.phase
        val waiting get() = sut.status.value.waitingChanges

        /** The start of each round, over all workers. */
        val roundTimes get() = rounds.flatMap { it.runs }
        val workers get() = rounds.size

        fun begin() {
            sut.start()
            scope.runCurrent()
        }

        fun pass(duration: Duration) {
            scope.advanceTimeBy(duration)
            scope.runCurrent()
        }

        fun signal(part: Part) {
            when (part) {
                Part.Owner -> feed.owner.value = feed.owner.value.copy(deviceId = "device-b")
                Part.Queue -> feed.queue.value = feed.queue.value.let { SyncQueue(it.waiting + 1, it.newestEntry + 1) }
                Part.Doorbell -> doorbell.tryEmit(DoorbellSignal.Rang)
                Part.Connection -> connection.tryEmit(Unit)
            }
            scope.runCurrent()
        }

        private fun <T> Flow<T>.leakingAs(part: Part): Flow<T> = onEach {
            if (leaking == part) {
                leaking = null
                leakTimeout()
            }
        }
    }

    @Test
    fun a_timeout_let_out_by_any_part_starts_sync_anew() = Part.entries.forEach { part ->
        runTest {
            val run = LeakingRun(this)
            run.begin()
            run.pass(1.seconds)
            run.leaking = part
            run.signal(part)
            run.pass(1.milliseconds)
            assertEquals(SyncPhase.Syncing, run.phase, "$part")
            assertEquals(1, run.workers, "$part")

            run.pass(2.seconds)

            assertEquals(listOf(0.seconds, 3.001.seconds), run.roundTimes, "$part")
            assertEquals(2, run.workers, "$part")
        }
    }

    /** The next signal of the same part is heard again. */
    @Test
    fun afterwards_the_part_is_heard_again() = runTest {
        val run = LeakingRun(this)
        run.begin()
        run.leaking = Part.Connection
        run.signal(Part.Connection)
        run.pass(2.001.seconds)
        run.pass(1.seconds)
        run.signal(Part.Connection)
        assertEquals(listOf(0.seconds, 2.001.seconds, 3.001.seconds), run.roundTimes)
        run.signal(Part.Queue)
        assertEquals(1, run.waiting)
    }

    @Test
    fun a_timeout_let_out_with_the_first_value_starts_sync_anew_too() = listOf(Part.Owner, Part.Queue).forEach { part ->
        runTest {
            val run = LeakingRun(this)
            run.leaking = part
            run.begin()
            run.pass(2.seconds)
            assertEquals(emptyList(), run.roundTimes, "$part")
            run.pass(1.milliseconds)
            assertEquals(listOf(2.001.seconds), run.roundTimes, "$part")
        }
    }

    @Test
    fun a_flow_without_a_failure_passes_as_it_is() = runTest {
        assertEquals(listOf(1, 2), flowOf(1, 2).withoutStrayCancellation().toList())
        assertEquals(emptyList(), emptyFlow<Int>().withoutStrayCancellation().toList())
        assertEquals(1, flowOf(1, 2).withoutStrayCancellation().first(), "Its own way to stop is a cancellation too")
    }

    @Test
    fun a_stray_cancellation_becomes_a_failure_and_a_failure_stays_what_it_is() = runTest {
        val stray = assertFailsWith<StrayCancellation> { flow<Int> { leakTimeout() }.withoutStrayCancellation().toList() }
        assertIs<TimeoutCancellationException>(stray.cause)
        assertFailsWith<NoSuchElementException> { flow<Int> { throw NoSuchElementException() }.withoutStrayCancellation().toList() }
    }

    /** Also if the part answers it with one of its own, as a client that is closed does. */
    @Test
    fun the_cancellation_of_the_collector_passes() = runTest {
        val cancelled = flow<Int> { awaitCancellation() }
        val answering = flow<Int> {
            try {
                awaitCancellation()
            } catch (_: CancellationException) {
                throw CancellationException("closed")
            }
        }
        listOf(cancelled, answering).forEach { part ->
            var stray: StrayCancellation? = null
            val collector = launch {
                try {
                    part.withoutStrayCancellation().collect { }
                } catch (failure: StrayCancellation) {
                    stray = failure
                }
            }
            runCurrent()
            collector.cancelAndJoin()
            assertNull(stray)
        }
    }
}

private suspend fun leakTimeout(): Nothing = withTimeout(1.milliseconds) { awaitCancellation() }
