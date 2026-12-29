package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.StoppableTransport
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.sync.RoundResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The faults of the random runs are what they claim to be: whether a request arrived is asked behind the bad line. */
class UnreliableTransportTest {
    private class Line(val world: SyncWorld) {
        val arrived = mutableListOf<String>()
        private val honest = StoppableTransport(world.transport, after = { arrived += it })
        val device = ConvergenceDevice(world, UnreliableTransport(honest))
        val line = device.line

        fun nameOnServer(): String? {
            val rows = world.server.read("users/${world.uid}/rows").toString()
            return Regex("\"name\":\"(\\w+)\"").find(rows)?.groupValues?.get(1)
        }
    }

    private fun lineTest(block: suspend Line.() -> Unit) = syncTest {
        saveStudent("ana", "First")
        Line(this).block()
    }

    @Test
    fun a_lost_answer_is_a_request_that_arrived() = lineTest {
        line.arm(Fault.LOST_ANSWER, BEFORE_FIRST_PUSH)
        assertEquals(RoundResult.TryLater, device.round())
        assertEquals("First", nameOnServer())
        assertEquals(setOf(Fault.LOST_ANSWER), line.effects)

        assertEquals(RoundResult.Done, device.round())
        assertEquals(1, arrived.count { it == StoppableTransport.PUSH }, "it was not sent again")
    }

    @Test
    fun a_dropped_request_did_not_arrive() = lineTest {
        line.arm(Fault.DROPPED_REQUEST, BEFORE_FIRST_PUSH)
        assertEquals(RoundResult.TryLater, device.round())
        assertEquals(null, nameOnServer())
        assertEquals(0, arrived.count { it == StoppableTransport.PUSH })
    }

    @Test
    fun a_kill_is_before_a_request_or_after_its_answer() = listOf(
        Fault.KILL_BEFORE_REQUEST to null,
        Fault.KILL_AFTER_ANSWER to "First",
    ).forEach { (fault, name) ->
        lineTest {
            line.arm(fault, BEFORE_FIRST_PUSH)
            assertFailsWith<AppStopped> { device.round() }
            assertEquals(name, nameOnServer())
            assertEquals(null, device.lastResult)
            assertEquals(RoundResult.Done, device.round(), "only one request is hit")
            assertEquals("First", nameOnServer())
        }
    }

    @Test
    fun nothing_arrives_offline() = lineTest {
        line.isOffline = true
        assertEquals(RoundResult.Unreachable, device.round())
        assertEquals(emptyList(), arrived)
        line.disarm()
        assertEquals(RoundResult.Done, device.round())
    }

    /** The late copy comes after a newer batch: the server must not take it, or the old name would be back. */
    @Test
    fun a_held_copy_arrives_late_and_is_refused() = lineTest {
        line.holdNextPush()
        assertEquals(RoundResult.TryLater, device.round())
        assertEquals(null, nameOnServer())
        assertEquals(true, line.hasHeldCopies)

        assertEquals(RoundResult.Done, device.round())
        world.saveStudent("ana", "Second")
        assertEquals(RoundResult.Done, device.round())
        assertEquals("Second", nameOnServer())

        assertEquals(listOf<PushOutcome>(PushOutcome.Refused), line.deliverHeld())
        assertEquals("Second", nameOnServer())
        assertEquals(false, line.hasHeldCopies)
    }

    @Test
    fun small_pages_need_several_requests() = lineTest {
        assertEquals(RoundResult.Done, device.round())
        repeat(3) { number ->
            world.server.advanceTime(1)
            world.saveStudent("s$number", "Pupil")
            device.round()
        }
        arrived.clear()
        val pages = mutableListOf<Boolean>()
        line.pageLimit = 1
        line.onPage = { pages += it }
        assertEquals(RoundResult.Done, device.round())
        assertEquals(listOf(Fault.SMALL_PAGE), line.effects.toList())
        assertEquals(pages.size, arrived.count { it == StoppableTransport.PULL })
        assertEquals(1, pages.count { it }, "one last page")
        assertEquals(true, pages.last())
    }

    private companion object {
        /** Requests of the first round of an empty account before it sends its batch. */
        const val BEFORE_FIRST_PUSH = 5
    }
}
