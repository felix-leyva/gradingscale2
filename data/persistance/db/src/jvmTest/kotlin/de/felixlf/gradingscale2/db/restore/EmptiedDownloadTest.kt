package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTransport
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.RoundResult
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The rows of a restored account go while a device downloads it completely. The epoch stays and nothing marks a deletion, so only
 * the empty answer tells. It must never delete what had not come yet (#117).
 */
class EmptiedDownloadTest {
    private val exam = SyncRowSamples.evaluation
    private val facts = SyncRowSamples.criterionGrade
    private val level = SyncRowSamples.grade
    private val style = key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2")
    private val gil = SyncItem.Student("gil", "Gil", sortKey = 90)

    private fun PullTestDevice.emptyRows() = account.server.write("users/${world.uid}/rows", JsonNull)

    private suspend fun PullTestDevice.prepare() {
        edit(version(exam, 1), gil)
        delete(style)
        restore()
    }

    /** What is here is all there is, so it goes up again: what the first pages brought as well as what never came. */
    private suspend fun PullTestDevice.assertAllHereAndSent(message: String) {
        val stored = snapshot()
        (SyncRowSamples.all.map { it.key } - style + gil.key).forEach {
            assertTrue(row(it) in stored, "$message: $it")
            assertTrue(isAliveOnServer(it), "$message: $it")
        }
        assertEquals(ContentHash.of(version(exam, 1)), stored[row(exam.key)], message)
        assertFalse(row(style) in stored, message)
        assertEquals(null, serverRow(style), message)
        assertEquals(emptyList(), notices(), message)
        assertEquals(2L to null, epochAndResync(), message)
        world.assertInSync(message)
    }

    @Test
    fun an_account_emptied_between_two_rounds_deletes_nothing() = (1..2).forEach { page ->
        syncedTest {
            prepare()
            val transport = PullTransport(world.transport, limit = 8)
            transport.onPageAnswered = { if (it == page) world.network.setOnline(false) }
            assertEquals(RoundResult.Unreachable, round(transport), "page $page")
            world.network.setOnline(true)
            assertTrue(world.inStore { state.read() }.cursor > 0, "page $page")
            assertEquals("OTHER_EPOCH", epochAndResync().second, "page $page")
            emptyRows()

            assertRound("page $page")

            assertAllHereAndSent("page $page")
        }
    }

    @Test
    fun an_account_emptied_between_two_pages_of_a_round_deletes_nothing() = (1..2).forEach { page ->
        syncedTest {
            prepare()
            val transport = PullTransport(world.transport, limit = 8)
            transport.onPageAnswered = { if (it == page) emptyRows() }

            assertEquals(RoundResult.Done, round(transport), "page $page")

            assertEquals(2, transport.pulls.count { it.since == 0L }, "page $page: begun again once")
            assertAllHereAndSent("page $page")
        }
    }

    /** An empty answer can also come from an account that is being deleted. Then nothing begins again. */
    @Test
    fun an_account_that_is_deleted_meanwhile_does_not_begin_again() = syncedTest {
        prepare()
        val transport = PullTransport(world.transport, limit = 8)
        transport.onPageAnswered = {
            if (it == 1) {
                emptyRows()
                account.server.write("accountState/${world.uid}/deleting", JsonPrimitive(1))
            }
        }

        assertTrue(round(transport) is RoundResult.Paused)

        assertTrue(world.inStore { state.read() }.cursor > 0)
        assertTrue(row(facts.key) in snapshot())
    }

    /** Known limit: rows that are left speak for the account, so what is gone before it came is missing like any other row. */
    @Test
    fun of_an_account_emptied_in_part_the_rows_not_yet_downloaded_go() = syncedTest {
        restore()
        val transport = PullTransport(world.transport, limit = 8)
        transport.onPageAnswered = { if (it == 1) forgetOnServer(listOf(level.key, facts.key)) }

        assertEquals(RoundResult.Done, round(transport))

        val stored = snapshot()
        assertTrue(row(level.key) in stored, "it had come already")
        assertFalse(row(facts.key) in stored)
        assertEquals(SyncRowSamples.all.size - 1, stored.keys.count { it.startsWith("row ") })
    }
}
