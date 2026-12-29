package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.entries
import de.felixlf.gradingscale2.db.PushSupport.failures
import de.felixlf.gradingscale2.db.PushSupport.refuseStudents
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.saveStudents
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.PushSupport.studentIds
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The app stops at each step of sending, and a new worker on the same database finishes: every row arrives exactly once. */
class PushCrashTest {
    private class AppStopped : RuntimeException()

    /** Returns false if the worker finished before it was stopped at [step]. */
    private fun interface Stop {
        suspend fun runUntil(world: SyncWorld, step: Int): Boolean
    }

    private val atRequest = Stop { world, step ->
        var passed = 0
        val stopHere: suspend (String) -> Unit = { if (passed++ == step) throw AppStopped() }
        val sut = world.worker(StoppableTransport(world.transport, before = stopHere, after = stopHere))
        isStopped { sut.push() }
    }

    /** With every later write failing too, the worker cannot go on after the first one. */
    private val atWrite = Stop { world, step ->
        world.driver.writesLeft = step
        val result = world.worker().push()
        world.driver.writesLeft = Int.MAX_VALUE
        assertTrue(result == PushResult.TryLater || result == PushResult.Done, "$result")
        result == PushResult.TryLater
    }

    private suspend fun isStopped(push: suspend () -> PushResult): Boolean = try {
        assertEquals(PushResult.Done, push())
        false
    } catch (_: AppStopped) {
        true
    }

    /** Stops at step 0, 1, 2, … on a new database each time, until the worker gets through. Returns the number of steps. */
    private fun stopEverywhere(stop: Stop, prepare: suspend SyncWorld.() -> Unit, verify: suspend SyncWorld.(step: String) -> Unit): Int =
        generateSequence(0) { it + 1 }.takeWhile { step ->
            runBlocking {
                SyncWorld.open().use { world ->
                    world.prepare()
                    val wasStopped = stop.runUntil(world, step)
                    assertEquals(PushResult.Done, world.worker().push(), "after a stop at step $step")
                    world.assertInSync("stopped at step $step")
                    world.verify("stopped at step $step")
                    wasStopped
                }
            }
        }.count()

    private suspend fun SyncWorld.editAndDelete() {
        storeTeacherData()
        assertEquals(PushResult.Done, worker().push())
        saveStudent("ben", "Benno")
        daos.evaluationDao.deleteEvaluation("e1").assertWritten()
    }

    private fun SyncWorld.verifyFirstUpload(step: String) {
        assertEquals(setOf(1L), serverRevs().values.toSet(), step)
        assertEquals(ROWS, serverRevs().size, step)
    }

    private fun SyncWorld.verifyChanges(step: String) {
        val (changed, unchanged) = serverRevs().entries.partition { (key, _) ->
            key == "students~ben" || listOf("evaluations~", "rosterRows~", "criterionGrades~").any(key::startsWith)
        }
        assertEquals(5, changed.size, step)
        assertEquals(setOf(2L), changed.map { it.value }.toSet(), step)
        assertEquals(setOf(1L), unchanged.map { it.value }.toSet(), step)
    }

    @Test
    fun a_stop_around_any_request_of_the_first_upload() {
        val steps = stopEverywhere(atRequest, { storeTeacherData() }) { verifyFirstUpload(it) }
        assertEquals(8, steps, "before and after meta, config, the batch and meta")
    }

    @Test
    fun a_stop_around_any_request_of_later_changes() {
        assertEquals(8, stopEverywhere(atRequest, { editAndDelete() }) { verifyChanges(it) })
    }

    @Test
    fun a_stop_at_any_write_of_the_first_upload() {
        val steps = stopEverywhere(atWrite, { storeTeacherData() }) { verifyFirstUpload(it) }
        assertEquals(ROWS + 2 + 1 + ROWS + 1 + 2, steps, "freeze: rows, batch, counter; sent; confirm: rows, epoch, entries and batch")
    }

    @Test
    fun a_stop_at_any_write_of_later_changes() {
        assertEquals(5 + 2 + 1 + 5 + 2, stopEverywhere(atWrite, { editAndDelete() }) { verifyChanges(it) })
    }

    @Test
    fun a_stop_at_any_step_after_a_lost_answer() {
        suspend fun SyncWorld.loseAnswer() {
            storeTeacherData()
            val transport = StoppableTransport(transport).apply { beforeNext(StoppableTransport.PUSH) { network.loseNextAnswer() } }
            assertEquals(PushResult.TryLater, worker(transport).push())
        }
        assertEquals(2, stopEverywhere(atRequest, { loseAnswer() }) { verifyFirstUpload(it) }, "before and after meta")
        assertEquals(1 + ROWS + 1 + 2, stopEverywhere(atWrite, { loseAnswer() }) { verifyFirstUpload(it) }, "unknown; confirm")
    }

    /** Another device was faster: refused, checked, burnt, taken back, pulled and sent again. */
    @Test
    fun a_stop_at_any_step_of_giving_up_a_refused_batch() {
        suspend fun SyncWorld.beBehind() {
            storeTeacherData()
            assertEquals(PushResult.Done, worker().push())
            server.write("users/$uid/rows/students~ben/rev", JsonPrimitive(2))
            saveStudent("ben", "Benno")
            daos.classDao.renameClass("k1", "10b").assertWritten()
        }

        fun SyncWorld.verify(step: String) {
            assertEquals(3L, serverRevs()["students~ben"], step)
            assertEquals(2L, serverRevs()["classes~k1"], step)
            assertEquals(setOf(1L), (serverRevs() - "students~ben" - "classes~k1").values.toSet(), step)
        }

        val requests = stopEverywhere(atRequest, { beBehind() }) { verify(it) }
        assertEquals(
            2 * (3 + 3 + 2 + 2 + 2),
            requests,
            "until refused; meta, account, config; burn and meta; pull: meta, page; again and meta",
        )
        // The pull: capture off, savepoint, known rev, its release, savepoint and release of the notices, cursor, capture on
        val writes = stopEverywhere(atWrite, { beBehind() }) { verify(it) }
        assertEquals(4 + 3 + 8 + 4 + 1 + 4, writes, "freeze; release; pull; freeze; sent; confirm")
    }

    /** One bad row among others: whatever is interrupted, the others arrive once and only the bad one fails. */
    @Test
    fun a_stop_at_any_step_of_finding_a_bad_row() {
        listOf(atRequest, atWrite).forEach { stop ->
            var step = 0
            do {
                val wasStopped = runBlocking {
                    SyncWorld.open().use { world ->
                        world.saveStudents(studentIds(3))
                        world.refuseStudents(listOf("s2"))
                        val wasStopped = stop.runUntil(world, step)
                        assertEquals(PushResult.Done, world.worker().push(), "after a stop at step $step")
                        assertEquals(mapOf("students~s1" to 1L, "students~s3" to 1L), world.serverRevs(), "step $step")
                        assertEquals(listOf("s2"), world.failures().map { it.substringBefore(":") }, "step $step")
                        assertEquals(1, world.entries().size, "step $step")
                        wasStopped
                    }
                }
                step++
            } while (wasStopped)
            assertTrue(step > 30, "$step")
        }
    }

    private companion object {
        /** Of `storeTeacherData`: a scale with 3 grades, a rubric, a class with 2 students, an evaluation with 2 roster rows and a grade. */
        const val ROWS = 14
    }
}
