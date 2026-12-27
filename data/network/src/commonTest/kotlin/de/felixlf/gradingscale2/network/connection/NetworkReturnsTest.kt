package de.felixlf.gradingscale2.network.connection

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class NetworkReturnsTest {
    private suspend fun signalsOf(vararg states: Boolean): Int = signalsOf(flowOf(*states.toTypedArray()))

    private suspend fun signalsOf(hasNetwork: Flow<Boolean>): Int = NetworkReturns(hasNetwork).signals().toList().size

    @Test
    fun the_state_at_the_beginning_is_no_signal() = runTest {
        assertEquals(0, signalsOf(true))
        assertEquals(0, signalsOf(false))
        assertEquals(0, signalsOf(true, true), "Android reports the network it has once more")
        assertEquals(0, signalsOf(true, false))
    }

    @Test
    fun each_change_from_no_network_to_a_network_is_one_signal() = runTest {
        assertEquals(1, signalsOf(false, true))
        assertEquals(1, signalsOf(true, false, true))
        assertEquals(1, signalsOf(true, true, false, false, true, true, true, false))
        assertEquals(2, signalsOf(false, true, false, true))
    }

    @Test
    fun a_failure_of_the_system_ends_the_signals_and_nothing_else() = runTest {
        val failures = listOf<suspend () -> Nothing>(
            { throw IllegalStateException("Too many callbacks") },
            { throw CancellationException("Not of the collector") },
            { withTimeout(1.milliseconds) { awaitCancellation() } },
        )
        failures.forEach { fail ->
            assertEquals(0, signalsOf(flow { fail() }))
            val afterTheFirst = flow {
                emit(false)
                emit(true)
                fail()
            }
            assertEquals(1, signalsOf(afterTheFirst))
        }
    }

    @Test
    fun a_failure_of_the_collector_is_not_swallowed() = runTest {
        assertFailsWith<NoSuchElementException> {
            NetworkReturns(flowOf(false, true)).signals().collect { throw NoSuchElementException() }
        }
    }

    @Test
    fun it_listens_only_while_somebody_collects() = runTest {
        val hasNetwork = MutableStateFlow(true)
        val sut = NetworkReturns(hasNetwork)
        val signals = sut.signals()
        assertEquals(0, hasNetwork.subscriptionCount.value)
        val collector = launch { signals.collect { } }
        runCurrent()
        assertEquals(1, hasNetwork.subscriptionCount.value)
        collector.cancelAndJoin()
        assertEquals(0, hasNetwork.subscriptionCount.value)
        assertTrue(collector.isCancelled)
    }
}
