package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.entries
import de.felixlf.gradingscale2.db.PushSupport.failures
import de.felixlf.gradingscale2.db.PushSupport.refuseNothing
import de.felixlf.gradingscale2.db.PushSupport.refuseStudents
import de.felixlf.gradingscale2.db.PushSupport.refused
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.saveStudents
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.PushSupport.studentIds
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.sync.PushResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Wrong rules or a bug refuse good rows as well. No such row may stay behind once the fault is gone. */
class GeneralFaultTest {
    private fun SyncWorld.refuseEverything() {
        server.refusesRow = { _, _ -> true }
    }

    @Test
    fun a_server_that_refuses_500_rows_fails_none_of_them() = syncTest {
        saveStudents(studentIds(500))
        refuseEverything()
        val transport = StoppableTransport(transport)

        assertEquals(PushResult.TryLater, worker(transport).push())

        assertEquals(12, transport.outcomes.refused())
        assertEquals(12, transport.sent.size)
        assertEquals(setOf("PENDING"), entries().map { it.substringAfter(": ") }.toSet())

        refuseNothing()
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(500, serverRevs().size)
        assertEquals(setOf(1L), serverRevs().values.toSet())
    }

    @Test
    fun one_refused_collection_does_not_stop_the_others() = syncTest {
        saveStudents(studentIds(20))
        storeTeacherData()
        server.refusesRow = { rowKey, _ -> rowKey.startsWith("students~") }

        assertEquals(PushResult.TryLater, worker().push())

        assertEquals(
            setOf("gradeScales", "grades", "rubrics", "classes", "evaluations"),
            serverRevs().keys.map { it.substringBefore("~") }.toSet(),
        )
        assertEquals(emptyList(), failures())

        refuseNothing()
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
    }

    @Test
    fun one_or_two_refused_rows_with_nothing_else_to_send_fail_and_three_do_not() = (1..3).forEach { count ->
        syncTest {
            val ids = studentIds(count)
            saveStudents(ids)
            refuseStudents(ids)

            assertEquals(if (count < 3) PushResult.Done else PushResult.TryLater, worker().push(), "$count")

            assertEquals(if (count < 3) ids.map { "$it: REFUSED_UPSERT" } else emptyList(), failures(), "$count")
            assertEquals(count, entries().size)
        }
    }

    @Test
    fun one_edit_per_run_during_a_fault_leaves_at_most_two_failed_until_it_is_over() = syncTest {
        refuseEverything()
        studentIds(5).forEachIndexed { index, id ->
            saveStudent(id, "Name $id")
            assertEquals(if (index < 2) PushResult.Done else PushResult.TryLater, worker().push(), id)
        }
        assertEquals(listOf("s1: REFUSED_UPSERT", "s2: REFUSED_UPSERT"), failures())

        refuseNothing()
        saveStudent("ana", "Ana")
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(6, serverRevs().size)
    }

    @Test
    fun a_fault_that_starts_after_an_accepted_batch_heals_too() = syncTest {
        saveStudents(studentIds(520))
        val transport = StoppableTransport(transport)
        transport.after = { if (it == PUSH) refuseEverything() }

        assertEquals(PushResult.TryLater, worker(transport).push())
        assertEquals(10, failures().size, "one run accuses no more")
        assertEquals(500, serverRevs().size)

        refuseNothing()
        assertEquals(PushResult.Done, worker().push())
        assertEquals(5, failures().size, "one run tries no more of them again")
        assertTrue(failures().all { it.endsWith("REFUSED_UPSERT") })
        saveStudent("s1", "One more edit")
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(520, serverRevs().size)
    }
}
