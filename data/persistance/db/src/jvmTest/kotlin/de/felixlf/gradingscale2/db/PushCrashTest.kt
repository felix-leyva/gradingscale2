package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.coroutines.runBlocking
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

    private companion object {
        /** Of `storeTeacherData`: a scale with 3 grades, a rubric, a class with 2 students, an evaluation with 2 roster rows and a grade. */
        const val ROWS = 14
    }
}
