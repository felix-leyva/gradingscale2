package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** In a pull of several pages a stored row is deleted with the last page, after the upserts of all pages. */
class WaitingTombstoneTest {
    private val eve = SyncItem.Student("eve", "Eve", sortKey = 20)
    private val ada = SyncRowSamples.student
    private val inUse = waits(ParkReason.IN_USE, 4)

    private val oneOfEach = listOf(
        key(SyncCollectionType.GradeScales, "g0"),
        key(SyncCollectionType.Grades, "g1b"),
        SyncRowSamples.rubric.key,
        key(SyncCollectionType.Classes, "k0"),
        ada.key,
        SyncRowSamples.member.key,
        SyncRowSamples.evaluation.key,
        SyncRowSamples.rosterRow.key,
        SyncRowSamples.criterionGrade.key,
    )

    /** The rows of the seed do not come again, so that the pages hold only what the test writes. */
    private suspend fun PullTestDevice.leaveOverlap() = world.inStore { state.setCursor(account.now + OVERLAP) }

    /** A pull whose first page does not hold the last write. Returns the state after that page. */
    private suspend fun PullTestDevice.pullInPages(isNews: Boolean = true): Map<String, String> {
        var afterFirstPage = emptyMap<String, String>()
        val transport = PullTransport(world.transport, limit = 2)
        transport.onPageAnswered = { if (it == 2) afterFirstPage = snapshot() }
        assertEquals(isNews, pull(transport = transport).getOrNull())
        assertTrue(transport.pulls.size > 1, "one page only")
        return afterFirstPage
    }

    /** Stops after the first page. */
    private suspend fun PullTestDevice.pullFirstPageOnly() {
        val transport = PullTransport(world.transport, limit = 2)
        transport.onPageAnswered = { if (it == 1) world.network.dropNextRequest() }
        assertTrue(pull(transport = transport).isLeft())
    }

    /** Two more rows after what the test has written, so that this is not on the last page. */
    private fun PullTestDevice.fillLastPage() = listOf("x1", "x2").forEach {
        account.put(SyncItem.Student(it, "Filler", sortKey = 30), rev = 1)
    }

    @Test
    fun the_tombstone_of_a_stored_row_waits_for_the_last_page() {
        assertEquals(SyncCollectionType.entries.toSet(), oneOfEach.map { it.collection }.toSet())
        oneOfEach.forEach { key ->
            syncedTest {
                leaveOverlap()
                account.delete(key, rev = 4)
                fillLastPage()
                val before = snapshot()

                val afterFirstPage = pullInPages()
                assertEquals(before[row(key)], afterFirstPage[row(key)], "$key")
                assertEquals(before[known(key)], afterFirstPage[known(key)], "$key")
                assertEquals(inUse, afterFirstPage[parked(key)], "$key")

                val after = snapshot()
                assertFalse(row(key) in after, "$key")
                assertTrue(after.getValue(known(key)).startsWith("4 deleted"), "$key")
                assertEquals(emptyList(), world.inStore { parkedRows.all() }, "$key")
                assertEquals(emptyList(), reports, "to wait is no fault")
            }
        }
    }

    @Test
    fun the_tombstone_of_a_row_that_is_not_stored_is_applied_at_once() = syncedTest {
        val deletedHere = SyncRowSamples.criterionGrade.key
        val neverSeen = key(SyncCollectionType.Students, "nobody")
        delete(deletedHere)
        leaveOverlap()
        account.batch {
            delete(deletedHere, rev = 4)
            delete(neverSeen, rev = 4)
        }
        fillLastPage()
        val afterFirstPage = pullInPages()
        listOf(deletedHere, neverSeen).forEach {
            assertEquals(dead(4), afterFirstPage[known(it)], "$it")
            assertFalse(parked(it) in afterFirstPage, "$it")
            assertFalse(entry(it) in afterFirstPage, "$it")
        }
    }

    // Rows that belong together on two pages

    @Test
    fun a_class_goes_with_its_member_from_a_page_before() = syncedTest {
        val club = key(SyncCollectionType.Classes, "k0")
        val member = key(SyncCollectionType.ClassMembers, "k0", "ben")
        leaveOverlap()
        account.delete(member, rev = 4)
        account.put(eve, rev = 1)
        account.delete(club, rev = 4)
        val afterFirstPage = pullInPages()
        assertTrue(row(member) in afterFirstPage)
        listOf(club, member).forEach { assertFalse(row(it) in snapshot(), "$it") }
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }

    /** The member comes before anybody can see that its class goes too, and has to stay with it. */
    @Test
    fun a_member_from_a_page_before_stays_with_its_class_in_use() = syncedTest {
        val classK2 = key(SyncCollectionType.Classes, "k2")
        val member = key(SyncCollectionType.ClassMembers, "k2", ADA)
        val rowsBefore = snapshot().filterKeys { it.startsWith("row") }
        leaveOverlap()
        account.delete(member, rev = 4)
        account.put(eve, rev = 1)
        account.delete(classK2, rev = 4)
        pullInPages()
        val after = snapshot()
        assertEquals(rowsBefore + (row(eve.key) to ContentHash.of(eve)), after.filterKeys { it.startsWith("row") })
        listOf(classK2, member).forEach { assertEquals(inUse, after[parked(it)], "$it") }
        assertEquals(emptyList(), reports)

        account.put(eve.copy(name = "Eva"), rev = 2)
        fillLastPage()
        pullInPages()
        assertEquals(after.filterKeys { "k2" in it }, snapshot().filterKeys { "k2" in it }, "nor does the next pull change it")
    }

    @Test
    fun an_evaluation_on_a_later_page_keeps_its_class() = syncedTest {
        val club = key(SyncCollectionType.Classes, "k0")
        val exam = SyncItem.Evaluation("e9", "r1", "New", "k0", sortKey = 30)
        leaveOverlap()
        account.delete(club, rev = 4)
        account.put(eve, rev = 1)
        account.put(exam, rev = 1)
        pullInPages()
        assertTrue(row(club) in snapshot())
        assertEquals(ContentHash.of(exam), snapshot()[row(exam.key)])
        assertEquals(inUse, snapshot()[parked(club)])
    }

    /** Deleted and restored on another device while this one reads: what hangs on the row here is not touched. */
    @Test
    fun a_row_that_comes_back_on_a_later_page_was_never_deleted() = syncedTest {
        val unsentGrade = version(SyncRowSamples.criterionGrade, 1)
        edit(unsentGrade)
        val before = snapshot()
        leaveOverlap()
        account.delete(ada.key, rev = 4)
        account.put(eve, rev = 1)
        val transport = PullTransport(world.transport, limit = 1)
        transport.onPageAnswered = { if (it == 1) account.put(ada, rev = 5) }
        assertEquals(true, pull(transport = transport).getOrNull())
        val after = snapshot()
        assertEquals(before.filterKeys { it.startsWith("row") }, after.filterKeys { it.startsWith("row") } - row(eve.key))
        assertEquals(PENDING, after[entry(unsentGrade.key)])
        assertEquals(alive(ada, 5), after[known(ada.key)])
        assertFalse(parked(ada.key) in after)
    }

    // Interrupted

    @Test
    fun after_an_interruption_the_row_is_held_and_a_pull_without_news_deletes_it() = syncedTest {
        val ben = SyncItem.Student("ben", "Ben", sortKey = 1)
        leaveOverlap()
        account.delete(ada.key, rev = 4)
        account.put(eve, rev = 1)
        pullFirstPageOnly()
        assertEquals(inUse, snapshot()[parked(ada.key)])

        edit(version(ben, 1), version(ada, 1))
        world.worker().push()
        assertEquals(alive(version(ben, 1), 4), snapshot()[known(ben.key)], "sent")
        assertEquals(PENDING, snapshot()[entry(ada.key)], "held")
        assertEquals(alive(ada, 3), snapshot()[known(ada.key)])

        world.inStore { state.setCursor(account.now + OVERLAP) }
        val transport = PullTransport(world.transport)
        assertEquals(true, pull(transport = transport).getOrNull())
        val after = snapshot()
        assertFalse(row(ada.key) in after)
        assertEquals(discardedBy(ada.key), after[entry(ada.key)])
        assertEquals(dead(4), after[known(ada.key)])
        assertFalse(parked(ada.key) in after)
    }

    @Test
    fun a_row_deleted_here_while_its_tombstone_waits_is_settled() = syncedTest {
        val grade = SyncRowSamples.criterionGrade.key
        leaveOverlap()
        account.delete(grade, rev = 4)
        account.put(eve, rev = 1)
        pullFirstPageOnly()
        delete(grade)
        assertPull()
        val after = snapshot()
        listOf(row(grade), entry(grade), parked(grade)).forEach { assertFalse(it in after, it) }
        assertEquals(dead(4), after[known(grade)])
    }

    /** As #111 left it: nothing needs the class any more, and the server does not send the tombstone again. */
    @Test
    fun an_entry_from_before_is_settled_by_the_next_pull() = syncedTest {
        val club = key(SyncCollectionType.Classes, "k0")
        account.delete(club, rev = 4)
        val source = account.row(club).toString()
        leaveOverlap()
        world.inStore { parkedRows.park(ParkedRow(ServerAccount.encoded(club), 4, source, ParkReason.IN_USE, "6")) }
        val changed = changesOf { assertPull() }
        assertEquals(GONE, changed[row(club)])
        assertEquals(GONE, changed[parked(club)])
    }

    // Entries for another reason

    @Test
    fun a_refused_tombstone_is_reported_once_also_by_pulls_of_several_pages() = listOf(1, 2).forEach { schema ->
        syncedTest {
            val grade = SyncRowSamples.criterionGrade.key
            val reason = if (schema == 1) ParkReason.REFUSED else ParkReason.NEWER_SCHEMA
            world.driver.failOn = "DELETE FROM criterion_grade"
            leaveOverlap()
            account.delete(grade, rev = 4, schema = schema)
            fillLastPage()
            pullInPages()
            assertEquals(waits(reason, 4), snapshot()[parked(grade)])
            assertEquals(listOf("criterionGrades $reason"), reports)

            // The same rows once more, the tombstone among them.
            val before = snapshot()
            world.inStore { state.setCursor(account.now - 2 * OVERLAP) }
            val afterFirstPage = pullInPages(isNews = false)
            assertEquals(waits(reason, 4), afterFirstPage[parked(grade)])
            assertEquals(before, snapshot())
            assertEquals(listOf("criterionGrades $reason"), reports)

            world.driver.failOn = null
            fillLastPage()
            account.put(eve, rev = 1)
            assertTrue(row(grade) in pullInPages())
            assertFalse(row(grade) in snapshot())
        }
    }

    /** The reason belonged to the version before it. */
    @Test
    fun a_tombstone_after_a_refused_upsert_waits_for_the_last_page_only() = syncedTest {
        leaveOverlap()
        account.put(version(ada, 1), rev = 4)
        world.driver.failOn = "UPDATE student"
        assertPull()
        assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(ada.key)])

        account.delete(ada.key, rev = 5)
        fillLastPage()
        assertEquals(waits(ParkReason.IN_USE, 5), pullInPages()[parked(ada.key)])
        assertFalse(row(ada.key) in snapshot())
        assertFalse(parked(ada.key) in snapshot())
    }

    /** Otherwise it would wait as unreadable by this very version, and nobody would try it again. */
    @Test
    fun a_tombstone_an_older_app_could_not_read_waits_for_the_last_page_too() = listOf(true, false).forEach { isPulledAgain ->
        syncedTest {
            val grade = SyncRowSamples.criterionGrade.key
            leaveOverlap()
            account.delete(grade, rev = 4)
            val source = account.row(grade).toString()
            if (!isPulledAgain) leaveOverlap()
            world.inStore { parkedRows.park(ParkedRow(ServerAccount.encoded(grade), 4, source, ParkReason.UNDECODABLE, "6")) }
            fillLastPage()
            account.put(eve, rev = 1)
            assertEquals(inUse, pullInPages()[parked(grade)])
            assertFalse(row(grade) in snapshot())
            assertFalse(parked(grade) in snapshot())
        }
    }

    private companion object {
        /** More than the 10 s of a pull, and no more than the time between two writes of [ServerAccount]. */
        const val OVERLAP = 20_000L
    }
}
