package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundTimeTest {
    private class FakeSystemTime(private val id: ULong? = 7u) : SystemTime {
        val events = mutableListOf<String>()
        var isOverAtOnce = false
        lateinit var over: () -> Unit

        override fun begin(onOver: () -> Unit): ULong? {
            events += "begin"
            over = onOver
            if (isOverAtOnce) over()
            return id
        }

        override fun end(id: ULong) {
            events += "end $id"
        }
    }

    private val system = FakeSystemTime()
    private val sut = LentBackgroundTime(system)

    @Test
    fun the_time_is_asked_for_before_the_block_and_given_back_after_it() = runTest {
        sut.during {
            system.events += "block"
            delay(1_000)
        }
        assertEquals(listOf("begin", "block", "end 7"), system.events)
        assertEquals(1_000, currentTime)
    }

    /** iOS ends the app if the time is not given back before the handler returns, whatever the block still does. */
    @Test
    fun when_the_time_is_over_it_is_given_back_at_once_and_the_caller_goes_on() = runTest {
        var hasReturned = false
        val caller = launch {
            sut.during {
                try {
                    awaitCancellation()
                } finally {
                    system.events += "block ends"
                }
            }
            hasReturned = true
        }
        runCurrent()
        system.over()
        assertEquals(listOf("begin", "end 7"), system.events)
        assertFalse(hasReturned)
        runCurrent()
        assertTrue(hasReturned)
        assertFalse(caller.isCancelled)
        system.over()
        assertEquals(listOf("begin", "end 7", "block ends"), system.events, "Given back once")
    }

    @Test
    fun time_that_is_over_before_it_began_is_given_back_and_the_block_does_not_run() = runTest {
        system.isOverAtOnce = true
        sut.during { system.events += "block" }
        assertEquals(listOf("begin", "end 7"), system.events)
    }

    @Test
    fun without_time_from_the_system_the_block_runs_all_the_same() = runTest {
        val refusing = FakeSystemTime(id = null)
        LentBackgroundTime(refusing).during { refusing.events += "block" }
        assertEquals(listOf("begin", "block"), refusing.events)
    }

    @Test
    fun a_cancelled_caller_gives_the_time_back() = runTest {
        var hasReturned = false
        val caller = launch {
            sut.during { awaitCancellation() }
            hasReturned = true
        }
        runCurrent()
        caller.cancelAndJoin()
        assertFalse(hasReturned)
        assertEquals(listOf("begin", "end 7"), system.events)
    }

    @Test
    fun a_failure_of_the_block_gives_the_time_back_and_passes() = runTest {
        assertFailsWith<IllegalStateException> { sut.during { error("a bug") } }
        assertEquals(listOf("begin", "end 7"), system.events)
    }

    @Test
    fun a_cancellation_that_the_block_lets_out_is_not_one_of_the_caller() = runTest {
        sut.during { throw CancellationException("stray") }
        assertEquals(listOf("begin", "end 7"), system.events)
    }

    @Test
    fun elsewhere_the_block_just_runs() = runTest { assertRunsToItsEnd(PlainBackgroundTime()) }

    private suspend fun TestScope.assertRunsToItsEnd(time: BackgroundTime) {
        time.during { delay(500) }
        assertEquals(500, currentTime)
    }
}
