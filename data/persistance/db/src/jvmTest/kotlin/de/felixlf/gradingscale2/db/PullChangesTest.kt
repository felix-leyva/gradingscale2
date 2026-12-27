package de.felixlf.gradingscale2.db

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.emptyTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.sync.PullProblem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a pull asks for, and what its answer means. */
class PullChangesTest {
    private fun student(number: Int) = SyncItem.Student("s$number", "Student $number", sortKey = number.toLong())

    private suspend fun PullTestDevice.epoch(): Long? = world.inStore { state.read() }.epoch

    private suspend fun PullTestDevice.cursor(): Long = world.inStore { state.read() }.cursor

    private suspend fun PullTestDevice.storedStudents(): List<Int> =
        snapshot().keys.mapNotNull { it.substringAfter("row students~s", "").toIntOrNull() }.sorted()

    private fun offline(): PullProblem = PullProblem.Server(TransportError.Unreachable)

    // Which rows it asks for

    @Test
    fun it_asks_from_ten_seconds_before_the_cursor_and_without_an_upper_limit() = syncedTest {
        val transport = PullTransport(world.transport)
        val cursor = cursor()
        account.setLastWrite(account.now + 5_000)
        assertEquals(false.right(), pull(transport = transport))
        assertEquals(listOf(PullRequest(cursor - 10_000, Long.MAX_VALUE, 2_000)), transport.pulls)
        assertEquals(1, transport.metaRequests)
        assertEquals(cursor, cursor(), "only a row moves it")
    }

    @Test
    fun it_never_asks_for_a_time_before_zero() = listOf(0L to 0L, 9_999L to 0L, 10_001L to 1L).forEach { (cursor, since) ->
        emptyTest {
            world.inStore { state.setCursor(cursor) }
            val transport = PullTransport(world.transport)
            pull(transport = transport)
            assertEquals(since, transport.pulls.single().since)
        }
    }

    @Test
    fun an_account_with_an_epoch_and_no_rows_is_complete_after_an_empty_page() = emptyTest {
        val transport = PullTransport(world.transport)
        assertEquals(false.right(), pull(transport = transport))
        assertEquals(1, transport.pulls.size)
        assertEquals(1L, epoch())

        val nextTransport = PullTransport(world.transport)
        assertEquals(false.right(), pull(transport = nextTransport))
        assertEquals(1, nextTransport.metaRequests, "nothing can be missing")
    }

    /** It moves behind the time at which the pull began. With an upper limit it would be in no page and look deleted. */
    @Test
    fun a_row_written_again_between_two_pages_arrives_in_the_same_pull() = emptyTest {
        (1..5).forEach { account.put(student(it), rev = 1) }
        val transport = PullTransport(world.transport, limit = 2)
        transport.onPageAnswered = { if (it == 1) account.put(student(4).copy(name = "Again"), rev = 2) }
        assertEquals(true.right(), pull(transport = transport))
        assertEquals((1..5).toList(), storedStudents())
        val rewritten = world.inStore { localRows.read(student(4).key) } as LocalRow.Present
        assertEquals("Again", (rewritten.item as SyncItem.Student).name)
        assertEquals(account.now, cursor())
    }

    @Test
    fun three_pages_are_taken_over_one_after_another() = emptyTest {
        (1..5).forEach { account.put(student(it), rev = 1) }
        val transport = PullTransport(world.transport, limit = 2)
        val cursors = mutableListOf<Long>()
        transport.onPageAnswered = { cursors += cursor() }
        assertEquals(true.right(), pull(transport = transport))
        assertEquals((1..5).toList(), storedStudents())
        assertEquals(account.now, cursor())
        // Each page repeats the last row of the one before.
        val first = account.now - 80_000
        assertEquals(listOf(0L, first + 20_000, first + 40_000, first + 60_000, first + 80_000), cursors)
        assertEquals(cursors.toList(), transport.pulls.map { it.since })
        assertEquals(setOf(Long.MAX_VALUE), transport.pulls.map { it.until }.toSet())
    }

    @Test
    fun an_error_on_the_second_page_keeps_the_first() = emptyTest {
        (1..5).forEach { account.put(student(it), rev = 1) }
        val transport = PullTransport(world.transport, limit = 2)
        transport.onPageAnswered = { if (it == 1) world.network.dropNextRequest() }
        assertEquals(offline().left(), pull(transport = transport))
        assertEquals(listOf(1, 2), storedStudents())
        assertEquals(account.now - 60_000, cursor())
        assertEquals(null, epoch(), "the download is not complete")

        assertPull()
        assertEquals((1..5).toList(), storedStudents())
        assertEquals(1L, epoch())
    }

    // Its result

    @Test
    fun news_on_any_page_is_news() = emptyTest {
        (1..3).forEach { account.put(student(it), rev = 1) }
        assertPull()
        world.inStore { state.setCursor(account.now - 60_000) }
        assertEquals(false.right(), pull(transport = PullTransport(world.transport, limit = 2)), "all is known")

        account.put(student(1).copy(name = "New"), rev = 2)
        account.put(student(2), rev = 1)
        account.put(student(3), rev = 1)
        assertEquals(true.right(), pull(transport = PullTransport(world.transport, limit = 2)), "on the first page only")
    }

    // The epoch

    @Test
    fun the_same_epoch_goes_on() = syncedTest {
        account.put(student(1), rev = 1)
        val transport = PullTransport(world.transport)
        assertEquals(true.right(), pull(transport = transport))
        assertEquals(1, transport.metaRequests, "a single page needs no second question")
    }

    @Test
    fun a_pull_of_several_pages_asks_for_the_known_epoch_once_more() = syncedTest {
        leaveOverlap()
        (1..5).forEach { account.put(student(it), rev = 1) }
        val transport = PullTransport(world.transport, limit = 2)
        val pagesBefore = mutableListOf<Int>()
        transport.onMetaAsked = { pagesBefore += transport.pulls.size }
        assertEquals(true.right(), pull(transport = transport))
        assertEquals(listOf(0, transport.pulls.size), pagesBefore, "before the first page and before the last one is applied")
        assertEquals((1..5).toList(), storedStudents())
        assertEquals(1L, epoch())
    }

    /** A deleted account answers with an empty page, which looks like the last one of a complete pull. */
    @Test
    fun a_known_epoch_that_changed_between_two_pages_leaves_the_waiting_deletion_alone() {
        val changes = mapOf<String, PullTestDevice.() -> Unit>(
            "restored" to { account.setEpoch(2) },
            "deleted" to { account.server.write("users/${world.uid}", JsonNull) },
        )
        changes.forEach { (name, change) ->
            (1..3).forEach { page ->
                syncedTest {
                    val ada = SyncRowSamples.student.key
                    leaveOverlap()
                    account.delete(ada, rev = 4)
                    fillLastPage()
                    var beforeLastPage = emptyMap<String, String>()
                    val transport = PullTransport(world.transport, limit = 2)
                    transport.onPageAnswered = { if (it == page) change() }
                    transport.onMetaAsked = { if (it == 2) beforeLastPage = snapshot() }

                    assertEquals(PullProblem.EpochChanged.left(), pull(transport = transport), "$name after page $page")

                    val after = snapshot()
                    assertEquals(beforeLastPage, after, "$name after page $page")
                    assertTrue(row(ada) in after, "$name after page $page")
                    assertEquals(waits(ParkReason.IN_USE, 4), after[parked(ada)], "$name after page $page")
                    assertEquals(1L, epoch(), "the old epoch stays, so that others notice too")
                }
            }
        }
    }

    /** The row that set the cursor comes with every pull. So one page without any row is no sign of rest. */
    @Test
    fun an_empty_answer_after_a_first_pull_is_checked_before_a_waiting_deletion_runs() {
        val ada = SyncRowSamples.student.key
        fun PullTestDevice.deleteData() = account.server.write("users/${world.uid}/rows", JsonNull)
        syncedTest {
            leaveOverlap()
            account.delete(ada, rev = 4)
            fillLastPage()
            pullFirstPageOnly()
            val before = snapshot()
            assertEquals(waits(ParkReason.IN_USE, 4), before[parked(ada)])
            val transport = PullTransport(world.transport)
            transport.onMetaAsked = {
                if (it == 1) deleteData()
                if (it == 2) account.setEpoch(null)
            }
            assertEquals(PullProblem.EpochChanged.left(), pull(transport = transport))
            assertEquals(before, snapshot())
        }
        syncedTest {
            deleteData()
            val transport = PullTransport(world.transport)
            assertEquals(false.right(), pull(transport = transport))
            assertEquals(2, transport.metaRequests, "asked, and the epoch is the same")
        }
    }

    @Test
    fun an_account_nobody_has_pushed_to_has_no_rows() = emptyTest {
        account.setEpoch(null)
        val transport = PullTransport(world.transport)
        val before = world.driver.dump()
        assertEquals(false.right(), pull(transport = transport))
        assertEquals(emptyList(), transport.pulls)
        assertEquals(before, world.driver.dump())
    }

    @Test
    fun another_epoch_fetches_and_writes_nothing() = listOf(2L, 0L, null).forEach { epoch ->
        syncedTest {
            account.put(student(1), rev = 1)
            account.setEpoch(epoch)
            val transport = PullTransport(world.transport)
            val before = world.driver.dump()
            assertEquals(PullProblem.EpochChanged.left(), pull(transport = transport), "$epoch")
            assertEquals(emptyList(), transport.pulls)
            assertEquals(before, world.driver.dump(), "the old epoch stays, so that others notice too")
        }
    }

    @Test
    fun the_first_download_stores_the_epoch_only_with_the_last_page() = emptyTest {
        (1..5).forEach { account.put(student(it), rev = 1) }
        val transport = PullTransport(world.transport, limit = 2)
        val epochs = mutableListOf<Long?>()
        transport.onPageAnswered = { epochs += epoch() }
        transport.onMetaAsked = { epochs += epoch() }
        assertEquals(true.right(), pull(transport = transport))
        assertTrue(epochs.size > 3 && epochs.all { it == null }, "$epochs")
        assertEquals(2, transport.metaRequests)
        assertEquals(1L, epoch())
    }

    @Test
    fun the_first_download_does_not_store_an_epoch_that_changed_meanwhile() = listOf(2L, null).forEach { later ->
        emptyTest {
            account.put(student(1), rev = 1)
            val transport = PullTransport(world.transport)
            transport.onMetaAsked = { if (it == 2) account.setEpoch(later) }
            assertEquals(PullProblem.EpochChanged.left(), pull(transport = transport))
            assertEquals(null, epoch())
            assertEquals(emptyList(), storedStudents(), "the only page is the last one")
            assertEquals(0L, cursor())
        }
    }

    @Test
    fun an_epoch_that_changed_before_the_last_page_keeps_the_pages_before_it() = emptyTest {
        (1..4).forEach { account.put(student(it), rev = 1) }
        val transport = PullTransport(world.transport, limit = 3)
        var beforeLastPage = emptyMap<String, String>()
        transport.onMetaAsked = {
            if (it == 2) {
                beforeLastPage = snapshot()
                account.setEpoch(2)
            }
        }
        assertEquals(PullProblem.EpochChanged.left(), pull(transport = transport))
        assertEquals(beforeLastPage, snapshot())
        assertEquals((1..3).toList(), storedStudents())
        assertEquals(null, epoch())

        assertPull()
        assertEquals((1..4).toList(), storedStudents())
        assertEquals(2L, epoch())
    }

    @Test
    fun without_an_answer_about_the_epoch_the_last_page_is_not_applied() = emptyTest {
        account.put(student(1), rev = 1)
        val transport = PullTransport(world.transport)
        transport.onMetaAsked = { if (it == 2) world.network.dropNextRequest() }
        assertEquals(offline().left(), pull(transport = transport))
        assertEquals(emptyList(), storedStudents())
        assertPull()
        assertEquals(1L, epoch())
    }

    @Test
    fun the_last_page_of_a_first_download_and_the_epoch_are_stored_together() = emptyTest {
        account.put(student(1), rev = 1)
        world.driver.failOn = "UPDATE sync_state SET epoch"
        assertEquals(PullProblem.NotStored.left(), pull())
        assertEquals(emptyList(), storedStudents())
        assertEquals(0L, cursor())
    }

    @Test
    fun the_first_download_does_not_store_the_epoch_after_a_reset() = emptyTest {
        (1..3).forEach { account.put(student(it), rev = 1) }
        val transport = PullTransport(world.transport, limit = 2)
        transport.onMetaAsked = { if (it == 2) world.inStore { state.setCursor(0) } }
        assertEquals(PullProblem.StateChanged.left(), pull(transport = transport))
        assertEquals(null, epoch())
        assertEquals(0L, cursor())
    }

    /** The restore script gives every row a new time and a higher rev, so all of them come after the cursor. */
    @Test
    fun an_interrupted_first_download_goes_on_although_the_epoch_was_raised() = emptyTest {
        (1..5).forEach { account.put(student(it), rev = 1) }
        val transport = PullTransport(world.transport, limit = 2)
        transport.onPageAnswered = { if (it == 1) world.network.dropNextRequest() }
        assertTrue(pull(transport = transport).isLeft())

        account.setEpoch(2)
        (1..5).forEach { account.put(student(it).copy(name = "Restored $it"), rev = 2) }
        assertPull()
        assertEquals(2L, epoch())
        val names = world.inStore { (1..5).map { localRows.read(student(it).key) } }
            .map { ((it as LocalRow.Present).item as SyncItem.Student).name }
        assertEquals((1..5).map { "Restored $it" }, names)
    }

    // Problems

    @Test
    fun a_problem_with_the_server_is_passed_on() = syncedTest {
        val before = world.driver.dump()
        world.network.setOnline(false)
        assertEquals(offline().left(), pull())
        world.network.setOnline(true)
        world.accounts.signOut()
        assertEquals(PullProblem.Server(TransportError.SignInNeeded).left(), pull())
        assertEquals(before, world.driver.dump())
    }

    @Test
    fun a_database_that_refuses_the_page_leaves_all_as_it_was() = syncedTest {
        account.put(student(1), rev = 1)
        val before = world.driver.dump()
        listOf("UPDATE sync_state SET capture", "UPDATE sync_state SET cursor", "INSERT INTO sync_parked").forEach { statement ->
            if ("parked" in statement) account.put(SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1), rev = 1)
            world.driver.failOn = statement
            assertEquals(PullProblem.NotStored.left(), pull(), statement)
            assertEquals(before, world.driver.dump(), statement)
        }
        world.driver.failOn = null
        assertPull()
        assertEquals(listOf(1), storedStudents())
    }

    @Test
    fun a_lost_state_row_is_not_stored() = syncedTest {
        world.driver.execute(null, "DELETE FROM sync_state", 0)
        assertEquals(PullProblem.NotStored.left(), pull())
    }

    /** The page of the second would move the cursor the first one has moved already. */
    @Test
    fun of_two_pulls_at_once_the_slower_one_stops() = emptyTest {
        (1..5).forEach { account.put(student(it), rev = 1) }
        val slow = PullTransport(world.transport, limit = 2)
        slow.onPageAnswered = { if (it == 1) delay(200) }
        val results = coroutineScope {
            listOf(async { pull(transport = slow) }, async { pull(transport = PullTransport(world.transport, limit = 2)) }).awaitAll()
        }
        assertEquals(listOf(PullProblem.StateChanged.left(), true.right()), results)
        assertEquals((1..5).toList(), storedStudents())
    }
}
