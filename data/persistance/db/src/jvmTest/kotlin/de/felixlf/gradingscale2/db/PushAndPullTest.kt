package de.felixlf.gradingscale2.db

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.entries
import de.felixlf.gradingscale2.db.PushSupport.failures
import de.felixlf.gradingscale2.db.PushSupport.puller
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.serverRow
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PULL
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.sync.PullProblem
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Both halves of the engine behind each other, on two devices of one teacher. No stand-ins. */
class PushAndPullTest {
    private fun twoNewDevices(block: suspend (phone: SyncWorld, laptop: SyncWorld) -> Unit) = runBlocking {
        val server = FakeSyncServer()
        SyncWorld.open(server, deviceId = "phone").use { phone ->
            SyncWorld.open(server, deviceId = "laptop").use { laptop -> block(phone, laptop) }
        }
    }

    /** Both have the rows of `storeTeacherData`, each at `rev` 1. */
    private fun twoDevices(block: suspend (phone: SyncWorld, laptop: SyncWorld) -> Unit) = twoNewDevices { phone, laptop ->
        phone.storeTeacherData()
        phone.assertPush()
        laptop.assertPull()
        block(phone, laptop)
    }

    private suspend fun SyncWorld.assertPush(expected: PushResult = PushResult.Done) = assertEquals(expected, worker().push())

    private suspend fun SyncWorld.assertPull(isNews: Boolean = true) = assertEquals(isNews.right(), puller().invoke())

    private suspend fun SyncWorld.nameOf(studentId: String): String? =
        driver.rows("SELECT name FROM student WHERE id = '$studentId'").singleOrNull()?.get("name")

    /** `row key by cause` of the changes that a deletion elsewhere took away. */
    private suspend fun SyncWorld.discarded(): List<String> =
        driver.rows("SELECT collection, k1, k2, k3, last_error FROM syncable WHERE status = 'DISCARDED'").map { entry ->
            val row = listOf("collection", "k1", "k2", "k3").joinToString("~") { entry.getValue(it)!! }.trimEnd('~')
            "$row by ${entry["last_error"]}"
        }

    @Test
    fun a_change_arrives_on_the_other_device_once() = twoDevices { phone, laptop ->
        laptop.assertInSync()
        val laptopLine = StoppableTransport(laptop.transport)
        assertEquals(PushResult.Done, laptop.worker(laptopLine).push())
        assertEquals(0, laptopLine.sent.size, "what was taken over is not sent back")

        phone.saveStudent("ben", "Benno")
        phone.assertPush()
        laptop.assertPull()
        assertEquals("Benno", laptop.nameOf("ben"))
        laptop.assertPull(isNews = false)
        phone.assertPull(isNews = false)
        assertEquals(PushResult.Done, laptop.worker(laptopLine).push())

        assertEquals(0, laptopLine.sent.size)
        listOf(phone, laptop).forEach { it.assertInSync() }
        assertEquals(mapOf("students~ben" to 2L), phone.serverRevs().filterValues { it != 1L })
    }

    /** The second device to sync wins (§7.1), here without a pull of its own: the refusal makes the push pull. */
    @Test
    fun a_stale_edit_is_refused_pulled_and_sent_again() = twoDevices { phone, laptop ->
        phone.saveStudent("ben", "Phone")
        laptop.saveStudent("ben", "Laptop")
        laptop.assertPush()
        val transport = StoppableTransport(phone.transport)

        assertEquals(PushResult.Done, phone.worker(transport).push())

        assertEquals(listOf(PushOutcome.Refused, PushOutcome.Committed), transport.outcomes)
        assertEquals("Phone", phone.nameOf("ben"))
        laptop.assertPull()
        assertEquals("Phone", laptop.nameOf("ben"))
        listOf(phone, laptop).forEach { it.assertInSync() }
        assertEquals(3L, phone.serverRevs()["students~ben"])
    }

    @Test
    fun the_same_edit_on_both_devices_is_not_sent_twice() = twoDevices { phone, laptop ->
        listOf(phone, laptop).forEach { it.saveStudent("ben", "Benno") }
        laptop.assertPush()
        val transport = StoppableTransport(phone.transport)

        assertEquals(PushResult.Done, phone.worker(transport).push())

        assertEquals(listOf<PushOutcome>(PushOutcome.Refused), transport.outcomes)
        phone.assertInSync()
        assertEquals(2L, phone.serverRevs()["students~ben"])
    }

    /** The pull waits for the answer of the batch, or it would take the own change for one of another device. */
    @Test
    fun a_pull_after_a_lost_answer_waits_until_the_batch_is_settled() = twoDevices { phone, laptop ->
        phone.saveStudent("ben", "Phone")
        val losing = StoppableTransport(phone.transport).apply { beforeNext(PUSH) { phone.network.loseNextAnswer() } }
        assertEquals(PushResult.TryLater, phone.worker(losing).push())
        laptop.assertPull()
        laptop.saveStudent("ben", "Laptop")
        laptop.assertPush()

        assertEquals(PullProblem.BatchInFlight.left(), phone.puller().invoke())
        assertEquals("Phone", phone.nameOf("ben"))

        val transport = StoppableTransport(phone.transport)
        assertEquals(PushResult.Done, phone.worker(transport).resolve())
        assertEquals(0, transport.sent.size, "it had arrived")
        phone.assertPull()
        assertEquals("Laptop", phone.nameOf("ben"), "the later change")
        phone.assertPush()
        listOf(phone, laptop).forEach { it.assertInSync() }
        assertEquals(3L, phone.serverRevs()["students~ben"])
    }

    /** As with any row the push is refused and pulls, but the pull merges the rubric (§7.3). */
    @Test
    fun a_stale_edit_of_a_rubric_is_merged_by_the_pull_and_sent_again() = twoDevices { phone, laptop ->
        phone.daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(name = "Phone")).assertWritten()
        phone.assertPull(isNews = false)
        laptop.daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(subject = "Laptop")).assertWritten()
        laptop.assertPush()
        val transport = StoppableTransport(phone.transport)

        assertEquals(PushResult.Done, phone.worker(transport).push())

        assertEquals(listOf(PushOutcome.Refused, PushOutcome.Committed), transport.outcomes)
        laptop.assertPull()
        val both = listOf(mapOf("name" to "Phone", "subject" to "Laptop"))
        listOf(phone, laptop).forEach {
            assertEquals(both, it.driver.rows("SELECT name, subject FROM rubric WHERE id = 'r1'"))
            it.assertInSync()
        }
        assertEquals(3L, phone.serverRevs()["rubrics~r1"])
    }

    /** The batch arrived, the row was edited again, and another device edited it too. */
    @Test
    fun an_edit_after_a_lost_answer_is_sent_on_top_of_the_other_device() = twoDevices { phone, laptop ->
        phone.saveStudent("ben", "Phone")
        val transport = StoppableTransport(phone.transport).apply { beforeNext(PUSH) { phone.network.loseNextAnswer() } }
        assertEquals(PushResult.TryLater, phone.worker(transport).push())
        phone.saveStudent("ben", "Phone again")
        laptop.assertPull()
        laptop.saveStudent("ben", "Laptop")
        laptop.assertPush()

        phone.assertPush()

        laptop.assertPull()
        listOf(phone, laptop).forEach {
            assertEquals("Phone again", it.nameOf("ben"))
            it.assertInSync()
        }
        assertEquals(4L, phone.serverRevs()["students~ben"])
    }

    /** Delete wins (Q-E), whichever device syncs first. */
    @Test
    fun a_deletion_wins_over_an_edit_that_comes_later() = twoDevices { phone, laptop ->
        laptop.daos.studentDao.deleteStudent("ben").assertWritten()
        laptop.assertPush()
        phone.saveStudent("ben", "Benno")
        phone.saveStudent("ana", "Ana")

        phone.assertPush()

        assertEquals(null, phone.nameOf("ben"))
        assertEquals(listOf("students~ben by students~ben"), phone.discarded())
        assertEquals(listOf("ben: DISCARDED"), phone.entries())
        assertEquals(1L, phone.serverRevs()["students~ana"], "the row beside it arrives")
        assertNotNull(phone.serverRow("students~ben")["deletedAt"])
        laptop.assertPull()
        laptop.assertInSync()
        assertEquals(null, laptop.nameOf("ben"))
    }

    @Test
    fun a_deletion_wins_over_an_edit_that_came_first() = twoDevices { phone, laptop ->
        laptop.saveStudent("ben", "Benno")
        laptop.assertPush()
        phone.daos.studentDao.deleteStudent("ben").assertWritten()

        phone.assertPush()

        phone.assertInSync()
        assertEquals(3L, phone.serverRevs()["students~ben"])
        laptop.assertPull()
        laptop.assertInSync()
        assertEquals(null, laptop.nameOf("ben"))
    }

    @Test
    fun a_deletion_on_both_devices_is_sent_once() = twoDevices { phone, laptop ->
        listOf(phone, laptop).forEach { it.daos.studentDao.deleteStudent("ben").assertWritten() }
        laptop.assertPush()
        val transport = StoppableTransport(phone.transport)

        assertEquals(PushResult.Done, phone.worker(transport).push())

        assertEquals(listOf<PushOutcome>(PushOutcome.Refused), transport.outcomes)
        phone.assertInSync()
        assertEquals(2L, phone.serverRevs()["students~ben"])
    }

    /** The notice of the lost edit does not stand in the way of the new row. */
    @Test
    fun a_student_made_again_after_a_deletion_elsewhere_arrives() = twoDevices { phone, laptop ->
        laptop.daos.studentDao.deleteStudent("ben").assertWritten()
        laptop.assertPush()
        phone.saveStudent("ben", "Benno")
        phone.assertPush()

        phone.saveStudent("ben", "Back")
        phone.assertPush()

        assertEquals(listOf("ben: DISCARDED"), phone.entries())
        laptop.assertPull()
        laptop.assertInSync()
        assertEquals("Back", laptop.nameOf("ben"))
        assertEquals(3L, phone.serverRevs()["students~ben"])
    }

    /** The grade has a key the server never saw, so only its parents refuse it (review M1). */
    @Test
    fun a_new_grade_of_a_student_deleted_elsewhere_is_discarded_and_blamed_on_nothing() = twoDevices { phone, laptop ->
        laptop.daos.studentDao.deleteStudent("ben").assertWritten()
        laptop.assertPush()
        phone.daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ben", "c2", "l1", 0.7)).assertWritten()
        phone.daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "e1/s0", "c2", "l1", 0.7)).assertWritten()

        phone.assertPush()

        // The laptop deleted the roster row of the student too, which goes before the student and takes the grade along.
        assertEquals(listOf("criterionGrades~e1~ben~c2 by rosterRows~e1~ben"), phone.discarded())
        assertEquals(emptyList(), phone.failures())
        assertEquals(emptyList(), phone.inStore { changes.pending() })
        assertEquals(1, phone.serverRevs().keys.count { it.startsWith("criterionGrades~") && it.endsWith("~c2") })
        laptop.assertPull()
        laptop.assertInSync()
    }

    /** The device that comes second has the rows of the first before it sends its own. */
    @Test
    fun a_second_device_downloads_before_it_sends() = twoNewDevices { phone, laptop ->
        phone.storeTeacherData()
        phone.assertPush()
        laptop.saveStudent("dora", "Dora")

        laptop.assertPush(PushResult.FullResyncNeeded)
        laptop.assertPull()
        laptop.assertPush()
        phone.assertPull()

        listOf(phone, laptop).forEach { it.assertInSync() }
        assertEquals(setOf(1L), phone.serverRevs().values.toSet())
    }

    @Test
    fun an_epoch_that_changes_during_the_pull_after_a_refusal_ends_the_push() = twoDevices { phone, laptop ->
        laptop.saveStudent("ben", "Laptop")
        laptop.assertPush()
        phone.saveStudent("ben", "Phone")
        val transport = StoppableTransport(phone.transport)
        // The burn has given the batch up; the next question is that of the pull.
        transport.before = { if (it == PUSH && transport.burns.size == 1) error("sent under another epoch") }
        transport.after = { if (transport.burns.size == 1 && it == StoppableTransport.META) phone.setEpoch(2) }

        assertEquals(PushResult.FullResyncNeeded, phone.worker(transport).push())

        assertEquals(listOf("ben: PENDING"), phone.entries())
        assertEquals("Phone", phone.nameOf("ben"))
        assertEquals(1L, phone.inStore { knownRows.find(ben.key) }?.rev, "nothing was applied")
    }

    /** The rows it had applied stay, and the next call goes on from there. */
    @Test
    fun a_pull_that_breaks_off_after_a_refusal_leaves_the_rows_for_the_next_call() = twoDevices { phone, laptop ->
        laptop.saveStudent("ben", "Laptop")
        laptop.assertPush()
        phone.saveStudent("ben", "Phone")
        val transport = StoppableTransport(phone.transport).apply { beforeNext(PULL) { phone.network.dropNextRequest() } }

        assertEquals(PushResult.TryLater, phone.worker(transport).push())
        assertEquals(listOf("ben: PENDING"), phone.entries())

        phone.assertPush()
        phone.assertInSync()
        assertEquals(3L, phone.serverRevs()["students~ben"])
    }

    /** Until #113 brings the class back: its evaluation waits here, is not blamed, and stops nothing else. */
    @Test
    fun an_evaluation_in_a_class_deleted_elsewhere_waits_and_the_rest_arrives() = twoDevices { phone, laptop ->
        laptop.daos.evaluationDao.deleteEvaluation("e1").assertWritten()
        laptop.daos.classDao.deleteClass("k1").assertWritten()
        laptop.assertPush()
        phone.daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r1", "New", classId = "k1")).assertWritten()
        phone.saveStudent("ana", "Ana")

        phone.assertPush()

        assertEquals(1L, phone.serverRevs()["students~ana"])
        assertEquals(emptyList(), phone.failures())
        assertEquals(emptyList(), phone.discarded())
        assertEquals(null, phone.serverRevs()["evaluations~e9"])
        val parked = phone.inStore { parkedRows.all() }.associate { it.rowKey to it.reason }
        assertEquals(ParkReason.IN_USE, parked["classes~k1"])
        assertEquals(listOf("e9"), phone.driver.rows("SELECT id FROM evaluation").map { it["id"] })
        val waiting = phone.entries()
        assertEquals(setOf("PENDING"), waiting.map { it.substringAfter(": ") }.toSet())

        val second = StoppableTransport(phone.transport)
        assertEquals(PushResult.Done, phone.worker(second).push())
        assertEquals(0, second.sent.size, "waiting costs no refused batch")
        assertEquals(waiting, phone.entries())
    }

    /** A newer app has added a field. This app would drop it, so its own edit waits for the update. */
    @Test
    fun an_edit_of_a_row_that_a_newer_app_wrote_waits_and_the_rest_arrives() = twoDevices { phone, _ ->
        val newerApp = ServerAccount(phone.server)
        newerApp.put(ben.copy(name = "Newer"), rev = 2, schema = 2, extra = mapOf("nick" to JsonPrimitive("B")))
        phone.saveStudent("ben", "Phone")
        phone.saveStudent("ana", "Ana")
        val transport = StoppableTransport(phone.transport)

        assertEquals(PushResult.Done, phone.worker(transport).push())

        assertEquals(listOf(PushOutcome.Refused, PushOutcome.Committed), transport.outcomes)
        assertEquals(listOf("ben: PENDING"), phone.entries())
        assertEquals("Phone", phone.nameOf("ben"))
        assertEquals(2L, phone.serverRevs()["students~ben"])
        assertEquals(1L, phone.serverRevs()["students~ana"])
    }

    private fun SyncWorld.setEpoch(epoch: Long) = server.write("users/$uid/meta/epoch", JsonPrimitive(epoch))

    private companion object {
        val ben = SyncItem.Student("ben", "Ben", sortKey = 2)
    }
}
