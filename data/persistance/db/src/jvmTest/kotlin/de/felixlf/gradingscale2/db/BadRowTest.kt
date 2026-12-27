package de.felixlf.gradingscale2.db

import arrow.core.right
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.entries
import de.felixlf.gradingscale2.db.PushSupport.failures
import de.felixlf.gradingscale2.db.PushSupport.puller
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
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.sync.PullChanges
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A row the server never takes fails alone, and all others arrive once. */
class BadRowTest {
    private val studentKeys = { ids: List<String> -> ids.map { "students~$it" }.toSet() }

    /** Before batch [number] with rows, counted from 1. */
    private fun StoppableTransport.beforeBatch(number: Int, action: suspend () -> Unit) {
        before = { if (it == PUSH && sent.size + 1 == number && burns.size + 1 >= number) action() }
    }

    private suspend fun SyncWorld.delete(id: String) = daos.studentDao.deleteStudent(id).assertWritten()

    /** Refuses students by name, so that an edit can repair one. */
    private fun SyncWorld.refuseName(vararg names: String) {
        server.refusesRow = { _, row -> row.jsonObject["v"]?.jsonObject?.get("name")?.jsonPrimitive?.content in names }
    }

    @Test
    fun one_bad_row_among_100_fails_and_the_others_arrive_once() = listOf(1, 50, 100).forEach { place ->
        syncTest {
            val ids = studentIds(100)
            saveStudents(ids)
            refuseStudents(listOf("s$place"))
            val transport = StoppableTransport(transport)

            assertEquals(PushResult.Done, worker(transport).push())

            assertEquals(listOf("s$place: REFUSED_UPSERT"), failures())
            assertEquals(1, entries().size)
            assertEquals(studentKeys(ids - "s$place"), serverRevs().keys)
            assertEquals(setOf(1L), serverRevs().values.toSet())
            assertTrue(transport.outcomes.refused() <= 8 && transport.sent.size <= 12, "${transport.outcomes}")
        }
    }

    @Test
    fun two_bad_rows_are_both_found() = syncTest {
        val ids = studentIds(20)
        saveStudents(ids)
        refuseStudents(listOf("s3", "s17"))

        assertEquals(PushResult.Done, worker().push())

        assertEquals(listOf("s17: REFUSED_UPSERT", "s3: REFUSED_UPSERT"), failures())
        assertEquals(studentKeys(ids - "s3" - "s17"), serverRevs().keys)
    }

    @Test
    fun the_children_of_a_bad_parent_wait_without_an_error() = syncTest {
        storeTeacherData()
        server.refusesRow = { rowKey, _ -> rowKey == "classes~k1" }

        assertEquals(PushResult.Done, worker().push())

        assertEquals(listOf("k1: REFUSED_UPSERT"), failures())
        val waiting = serverRevs().keys.map { it.substringBefore("~") }.toSet()
        assertEquals(setOf("gradeScales", "grades", "rubrics", "students"), waiting)

        refuseNothing()
        daos.classDao.renameClass("k1", "10b").assertWritten()
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(setOf(1L), serverRevs().values.toSet())
    }

    @Test
    fun an_edit_of_a_failed_row_is_sent_again() = syncTest {
        saveStudent("ana", "Bad")
        saveStudent("ben", "Ben")
        refuseName("Bad")
        assertEquals(PushResult.Done, worker().push())
        assertEquals(listOf("ana: FAILED"), entries())

        saveStudent("ana", "Ana")
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(setOf(1L), serverRevs().values.toSet())
    }

    @Test
    fun a_bad_row_fails_for_good_after_one_more_try() = syncTest {
        saveStudents(studentIds(3))
        refuseStudents(listOf("s2"))
        assertEquals(PushResult.Done, worker().push())
        assertEquals(listOf("s2: REFUSED_UPSERT"), failures())

        saveStudent("ana", "Ana")
        val second = StoppableTransport(transport)
        assertEquals(PushResult.Done, worker(second).push())
        assertEquals(listOf("s2: REFUSED"), failures())
        assertEquals(listOf(PushOutcome.Committed, PushOutcome.Refused, PushOutcome.Refused), second.outcomes)

        saveStudent("ana", "Anna")
        val third = StoppableTransport(transport)
        assertEquals(PushResult.Done, worker(third).push())
        assertEquals(listOf<PushOutcome>(PushOutcome.Committed), third.outcomes)
        assertEquals(listOf("s2: REFUSED"), failures())
    }

    @Test
    fun a_row_edited_while_it_is_refused_alone_is_sent_with_its_new_content() = syncTest {
        saveStudent("ana", "Bad")
        refuseName("Bad")
        val transport = StoppableTransport(transport)
        transport.beforeBatch(2) { saveStudent("ana", "Ana") }

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(3, transport.sent.size)
        assertInSync()
    }

    /** Between the accusation and the accepted row that proves it. */
    @Test
    fun an_accused_row_that_changes_before_it_is_proven_goes_again() = syncTest {
        listOf("s1" to "Bad", "s2" to "Two", "s3" to "Three").forEach { (id, name) -> saveStudent(id, name) }
        refuseName("Bad")
        val transport = StoppableTransport(transport)
        transport.beforeBatch(4) { saveStudent("s1", "One") }

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(PushOutcome.Refused, transport.outcomes[2], "s1 alone")
        assertInSync()
        assertEquals(setOf(1L), serverRevs().values.toSet())
    }

    @Test
    fun an_accused_row_edited_back_to_what_was_refused_fails() = syncTest {
        listOf("s1" to "Bad", "s2" to "Two", "s3" to "Three").forEach { (id, name) -> saveStudent(id, name) }
        refuseName("Bad")
        val transport = StoppableTransport(transport)
        transport.beforeBatch(4) {
            saveStudent("s1", "One")
            saveStudent("s1", "Bad")
        }

        assertEquals(PushResult.Done, worker(transport).push())
        assertEquals(listOf("s1: REFUSED_UPSERT"), failures())
    }

    /** The pull after the refusal of the second row brings news about the first one. */
    @Test
    fun an_accused_row_that_another_device_wrote_meanwhile_goes_again() = syncTest {
        saveStudent("s1", "One")
        assertEquals(PushResult.Done, worker().push())
        listOf("s1" to "Bad", "s2" to "Worse", "s3" to "Three").forEach { (id, name) -> saveStudent(id, name) }
        refuseName("Bad", "Worse")
        val transport = StoppableTransport(transport)
        transport.beforeBatch(4) {
            server.write("users/$uid/rows/students~s1/rev", JsonPrimitive(5))
            refuseName("Worse")
        }

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(listOf("s2: REFUSED_UPSERT"), failures())
        assertEquals(1, entries().size)
        assertEquals(mapOf("students~s1" to 6L, "students~s3" to 1L), serverRevs())
    }

    @Test
    fun an_accused_row_that_is_deleted_before_it_is_proven_goes_as_a_deletion() = syncTest {
        saveStudent("s1", "One")
        assertEquals(PushResult.Done, worker().push())
        listOf("s1" to "Bad", "s2" to "Two", "s3" to "Three").forEach { (id, name) -> saveStudent(id, name) }
        refuseName("Bad")
        val transport = StoppableTransport(transport)
        transport.beforeBatch(4) { delete("s1") }

        assertEquals(PushResult.Done, worker(transport).push())
        assertInSync()
        assertEquals(2L, serverRevs()["students~s1"])
    }

    /** The class is the only one of its group, but the call ends before everything was tried. */
    @Test
    fun a_call_that_stops_early_fails_only_what_is_proven() = syncTest {
        val bad = (1..10).map { "s$it" }
        daos.seedClass("k1", "9b").assertWritten()
        saveStudent("good", "Good")
        saveStudents(bad)
        server.refusesRow = { rowKey, _ -> rowKey == "classes~k1" || rowKey.removePrefix("students~") in bad }

        assertEquals(PushResult.TryLater, worker().push())

        assertEquals(bad.take(9).map { "$it: REFUSED_UPSERT" }, failures())
        assertEquals(setOf("s10: PENDING", "k1: PENDING"), entries().filter { "PENDING" in it }.toSet())
    }

    /** Nothing of its group proves the class bad, and at the end it is no longer what was refused. */
    @Test
    fun an_accused_row_that_changed_before_the_end_stays_pending() = syncTest {
        daos.seedClass("k1", "Bad").assertWritten()
        saveStudent("ana", "Ana")
        refuseName("Bad")
        val transport = StoppableTransport(transport)
        transport.beforeBatch(4) { daos.classDao.renameClass("k1", "9b").assertWritten() }

        assertEquals(PushResult.TryLater, worker(transport).push())
        assertEquals(listOf("k1: PENDING"), entries())
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
    }

    @Test
    fun a_row_that_changes_at_every_refusal_ends_the_run() = syncTest {
        saveStudent("ana", "Name")
        refuseStudents(listOf("ana"))
        val transport = StoppableTransport(transport)
        var edits = 0
        transport.before = { if (it == PUSH && transport.sent.size == transport.burns.size) saveStudent("ana", "Edit ${++edits}") }

        assertEquals(PushResult.TryLater, worker(transport).push())

        assertEquals(1 + 6, transport.sent.size, "the first refusal, one that found an edit, and five resends")
        assertEquals(listOf("ana: PENDING"), entries())
    }

    /** A newer app wrote it between the first pull and the second, and this app cannot read it. */
    @Test
    fun a_refused_row_that_the_pull_parks_is_not_blamed() = syncTest {
        saveStudent("ben", "Ben")
        assertEquals(PushResult.Done, worker().push())
        val otherDevice = ServerAccount(server)
        saveStudent("ana", "Ana")
        refuseStudents(listOf("ana"))
        val transport = StoppableTransport(transport)
        transport.beforeBatch(2) {
            otherDevice.putRaw("students~ana") { time ->
                JsonObject(
                    ServerAccount.envelope(rev = 1, time) +
                        mapOf("c" to JsonPrimitive("students"), "s" to JsonPrimitive(2), "v" to JsonPrimitive("new")),
                )
            }
        }

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(2, transport.sent.size)
        assertEquals(listOf("ana: PENDING"), entries())
        assertEquals(setOf("students~ana"), inStore { parkedRows.heldKeys() })
    }

    /** The first half has nothing to send any more. */
    @Test
    fun a_half_that_builds_nothing_does_not_end_the_run() = syncTest {
        saveStudents(studentIds(4))
        refuseStudents(listOf("s4"))
        val transport = StoppableTransport(transport)
        transport.before = { request ->
            if (request == PUSH && transport.sent.size == 2 && transport.burns.size == 1) listOf("s1", "s2").forEach { delete(it) }
        }

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(setOf("students~s3"), serverRevs().keys)
        assertEquals(listOf("s4: FAILED"), entries())
    }

    /** The first of its writes creates the epoch, which this device learns from the pull. */
    @Test
    fun another_device_that_writes_before_every_pull_does_not_stop_the_good_rows() = syncTest {
        val ids = studentIds(100)
        saveStudents(ids)
        refuseStudents(listOf("s70"))
        SyncWorld.open(server, uid, deviceId = "device-2").use { other ->
            var written = 0
            val pull = PullChanges {
                other.saveStudent("other${++written}", "Other")
                assertEquals(PushResult.Done, other.worker().push())
                puller().invoke().also { assertEquals(true.right(), it) }
            }

            assertEquals(PushResult.Done, worker(pull = pull).push())

            assertTrue(written > 1)
            assertEquals(listOf("s70: REFUSED_UPSERT"), failures())
            assertEquals(studentKeys(ids - "s70") + (1..written).map { "students~other$it" }, serverRevs().keys)
            assertEquals(99 + written + 1, driver.rows("SELECT id FROM student").size)
        }
    }

    @Test
    fun three_bad_rows_before_97_good_ones_hold_them_up_for_one_call() = syncTest {
        val ids = studentIds(100)
        val bad = ids.take(3)
        saveStudents(ids)
        refuseStudents(bad)

        assertEquals(PushResult.TryLater, worker().push())
        assertEquals(emptyList(), failures())
        assertEquals(PushResult.Done, worker().push())

        assertEquals(studentKeys(ids - bad.toSet()), serverRevs().keys)
        assertEquals(bad.map { "$it: REFUSED_UPSERT" }, failures())
    }

    @Test
    fun three_bad_deletions_before_97_good_ones_hold_them_up_for_one_call() = syncTest {
        val ids = studentIds(100)
        val bad = ids.take(3)
        saveStudents(ids)
        assertEquals(PushResult.Done, worker().push())
        ids.forEach { delete(it) }
        refuseStudents(bad)

        assertEquals(PushResult.TryLater, worker().push())
        assertEquals(PushResult.Done, worker().push())

        assertEquals(studentKeys(bad), serverRevs().filterValues { it == 1L }.keys)
        assertEquals(97, serverRevs().count { it.value == 2L })
        assertEquals(bad.map { "$it: REFUSED_DELETE" }, failures())
    }
}
