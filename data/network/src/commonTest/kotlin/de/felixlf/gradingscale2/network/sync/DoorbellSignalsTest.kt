package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class DoorbellSignalsTest {
    private class Connection(val at: Long, val forceRefresh: Boolean)

    private val connections = mutableListOf<Connection>()

    /** Each connection plays the next script; the last one repeats. */
    private fun TestScope.stream(vararg scripts: Flow<StreamEvent>) = DoorbellStream { forceRefresh ->
        val script = scripts[minOf(connections.size, scripts.lastIndex)]
        connections += Connection(currentTime, forceRefresh)
        script
    }

    private fun sending(vararg events: StreamEvent) = flow {
        events.forEach { emit(it) }
    }

    private fun staysOpen(vararg events: StreamEvent) = flow {
        events.forEach { emit(it) }
        awaitCancellation()
    }

    private suspend fun signals(stream: DoorbellStream, count: Int) = doorbellSignals(stream).take(count).toList()

    @Test
    fun changesRingAndAKeepAliveDoesNot() = runTest {
        val stream = stream(sending(StreamEvent.Changed, StreamEvent.KeepAlive, StreamEvent.Changed))

        assertEquals(listOf(DoorbellSignal.Rang, DoorbellSignal.Rang, DoorbellSignal.Lost), signals(stream, 3))
    }

    @Test
    fun theWaitDoublesUpToFiveMinutesForConnectionsWhichSayNothing() = runTest {
        signals(stream(sending()), 11)

        val waits = connections.zipWithNext { earlier, later -> later.at - earlier.at }
        assertEquals(listOf<Long>(2_000, 4_000, 8_000, 16_000, 32_000, 64_000, 128_000, 256_000, 300_000, 300_000), waits)
    }

    @Test
    fun aConnectionWhichSaidSomethingStartsTheWaitOver() = runTest {
        val stream = stream(sending(), sending(), sending(StreamEvent.KeepAlive), sending())

        signals(stream, 5)

        assertEquals(listOf<Long>(2_000, 4_000, 2_000, 4_000), connections.zipWithNext { a, b -> b.at - a.at })
    }

    @Test
    fun silenceForSeventySecondsEndsTheConnection() = runTest {
        val silentAfterAnEvent = flow {
            emit(StreamEvent.KeepAlive)
            kotlinx.coroutines.delay(69_000)
            emit(StreamEvent.Changed)
            awaitCancellation()
        }

        val signals = signals(stream(silentAfterAnEvent, staysOpen(StreamEvent.Changed)), 3)

        assertEquals(listOf(DoorbellSignal.Rang, DoorbellSignal.Lost, DoorbellSignal.Rang), signals)
        assertEquals(69_000 + 70_000 + 2_000, connections.last().at)
    }

    @Test
    fun onlyARefusedTokenIsRenewedForTheNextConnection() = runTest {
        val stream = stream(
            staysOpen(StreamEvent.Unauthorized),
            staysOpen(StreamEvent.Cancelled),
            staysOpen(StreamEvent.Changed),
        )

        val signals = signals(stream, 3)

        assertEquals(listOf(DoorbellSignal.Lost, DoorbellSignal.Lost, DoorbellSignal.Rang), signals)
        assertEquals(listOf(false, true, false), connections.map { it.forceRefresh })
    }

    @Test
    fun aFailingOrCancelledConnectionIsJustAnEnd() = runTest {
        val failing = flow<StreamEvent> { throw IllegalStateException("socket") }
        val cancelledInside = flow<StreamEvent> { throw CancellationException("the engine closed it") }

        val signals = signals(stream(failing, cancelledInside, staysOpen(StreamEvent.Changed)), 3)

        assertEquals(listOf(DoorbellSignal.Lost, DoorbellSignal.Lost, DoorbellSignal.Rang), signals)
    }

    @Test
    fun theEventsOfTheDatabaseAreRecognised() {
        val expected = mapOf(
            "put" to StreamEvent.Changed,
            "patch" to StreamEvent.Changed,
            "keep-alive" to StreamEvent.KeepAlive,
            "auth_revoked" to StreamEvent.Unauthorized,
            "cancel" to StreamEvent.Cancelled,
            "anything" to StreamEvent.KeepAlive,
        )

        expected.forEach { (name, event) -> assertEquals(event, StreamEvent.of(name), name) }
    }
}
