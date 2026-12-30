package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTransport
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.StoppableTransport
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.RoundResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The app stops anywhere in a complete download, and a new one on the same database finishes: always with the same end. */
class ResyncCrashTest {
    private class AppStopped : RuntimeException()

    private val exam = SyncRowSamples.evaluation
    private val scale = SyncRowSamples.scale
    private val facts = SyncRowSamples.criterionGrade
    private val style = key(SyncCollectionType.CriterionGrades, "e1", SyncRowSamples.ADA, "c2")
    private val ofBen = key(SyncCollectionType.CriterionGrades, "e1", "ben", "c1a")
    private val gil = SyncItem.Student("gil", "Gil", sortKey = 90)

    /** A deleted, a missing and a changed row on the server; an edit, a deletion and a new row here. */
    private suspend fun PullTestDevice.prepare() {
        edit(version(exam, 1), gil)
        delete(style)
        restore(changed = listOf(version(scale, 9)), deleted = listOf(facts.key))
        forgetOnServer(listOf(ofBen))
    }

    private suspend fun PullTestDevice.assertEnd(what: String) {
        assertRound(what)
        val rows = snapshot()
        listOf(version(exam, 1), gil, version(scale, 9)).forEach {
            assertEquals(ContentHash.of(it), rows[row(it.key)], "$what: ${it.key}")
        }
        listOf(facts.key, style, ofBen).forEach { assertFalse(row(it) in rows, "$what: $it") }
        assertEquals(SyncRowSamples.all.size - 3 + 1, rows.keys.count { it.startsWith("row ") }, what)
        assertEquals(emptyMap(), rows.filterKeys { it.startsWith("parked") }, what)
        assertEquals(emptyList(), notices(), what)
        assertEquals(2L to null, epochAndResync(), what)
        world.assertInSync(what)
    }

    /** Counts the steps up to the first round that nothing stops. */
    private fun stopEverywhere(stopAt: suspend PullTestDevice.(step: Int) -> Boolean): Int =
        generateSequence(0) { it + 1 }.takeWhile { step ->
            var wasStopped = false
            syncedTest {
                prepare()
                wasStopped = stopAt(step)
                assertEnd("stopped at $step")
            }
            wasStopped
        }.count()

    @Test
    fun a_stop_around_any_request() {
        val steps = stopEverywhere { step ->
            var passed = 0
            val stopHere: suspend (String) -> Unit = { if (passed++ == step) throw AppStopped() }
            val line = StoppableTransport(PullTransport(world.transport, limit = 8), before = stopHere, after = stopHere)
            try {
                assertEquals(RoundResult.Done, round(line))
                false
            } catch (_: AppStopped) {
                true
            }
        }
        assertTrue(steps > 25, "$steps")
    }

    /** All later writes fail too, so what follows the stop is left to the next round. */
    @Test
    fun a_stop_at_any_write() {
        val steps = stopEverywhere { step ->
            world.driver.writesLeft = step
            val end = round(PullTransport(world.transport, limit = 8))
            world.driver.writesLeft = Int.MAX_VALUE
            end != RoundResult.Done
        }
        assertTrue(steps > 100, "$steps")
    }

    /** The teacher goes on working. Neither what has come already nor what is still to come may take it back. */
    @Test
    fun an_edit_and_a_deletion_between_two_pages() = (1..6).forEach { page ->
        syncedTest {
            restore(changed = listOf(version(scale, 9), version(exam, 9)), deleted = listOf(facts.key))
            forgetOnServer(listOf(ofBen))
            val transport = PullTransport(world.transport, limit = 8)
            transport.onPageAnswered = {
                if (it == page) {
                    edit(version(exam, 1), gil)
                    delete(style)
                }
            }

            assertEquals(RoundResult.Done, round(transport), "page $page")

            assertTrue(transport.pulls.size >= page, "page $page")
            assertEnd("page $page")
        }
    }

    /** Deleted here while the download runs, and the page that brings it again comes later. */
    @Test
    fun a_deletion_of_something_big_between_two_pages() = (1..6).forEach { page ->
        syncedTest {
            restore()
            val transport = PullTransport(world.transport, limit = 8)
            transport.onPageAnswered = { if (it == page) delete(exam.key) }

            assertEquals(RoundResult.Done, round(transport), "page $page")

            withChildren(exam.key).forEach {
                assertFalse(row(it) in snapshot(), "page $page: $it")
                assertFalse(isAliveOnServer(it), "page $page: $it")
            }
            world.assertInSync("page $page")
        }
    }
}
