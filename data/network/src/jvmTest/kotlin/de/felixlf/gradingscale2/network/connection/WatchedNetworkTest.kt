package de.felixlf.gradingscale2.network.connection

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.net.InetAddress
import java.net.SocketException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WatchedNetworkTest {
    /** The times of the signals. Null in [states]: that look fails. The last state stays. */
    private fun TestScope.signalTimes(vararg states: Boolean?): List<Long> {
        val times = mutableListOf<Long>()
        val looks = states.iterator()
        var state: Boolean? = null
        val network = watchedNetwork {
            if (looks.hasNext()) state = looks.next()
            state ?: throw SocketException()
        }
        backgroundScope.launch { NetworkReturns(network).signals().collect { times += currentTime } }
        advanceTimeBy(60_000)
        runCurrent()
        return times
    }

    @Test
    fun a_network_that_comes_back_is_seen_with_the_next_look() = runTest {
        assertEquals(listOf(10_000L), signalTimes(true, false, true))
    }

    @Test
    fun a_look_that_fails_is_neither_a_loss_nor_the_end() = runTest {
        assertEquals(emptyList(), signalTimes(true, null, true))
        assertEquals(listOf(60_000L + 15_000L), signalTimes(null, false, null, true))
    }

    @Test
    fun only_an_address_beyond_the_own_cable_counts() {
        listOf("192.168.1.7", "10.0.0.4", "2001:db8::1").forEach {
            assertTrue(InetAddress.getByName(it).reachesTheNetwork(), it)
        }
        listOf("127.0.0.1", "::1", "169.254.10.1", "fe80::1", "0.0.0.0").forEach {
            assertFalse(InetAddress.getByName(it).reachesTheNetwork(), it)
        }
    }

    @Test
    fun the_interfaces_of_this_machine_can_be_read() {
        hasNetworkAddress()
    }
}
