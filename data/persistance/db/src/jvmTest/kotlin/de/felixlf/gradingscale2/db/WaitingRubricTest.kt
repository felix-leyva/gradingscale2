package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.setAside
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A rubric that would take grades along waits for the last page, because a later page can still decide about both. */
class WaitingRubricTest {
    private val essay = SyncRowSamples.rubric
    private val eve = SyncItem.Student("eve", "Eve", sortKey = 20)
    private val inUse = waits(ParkReason.IN_USE, 4)
    private val lost = SyncItem.CriterionGrade("e1", ADA, "c2", "l2")
    private val halves = persistentListOf(Criterion("c2a", "Words", 0.5), Criterion("c2b", "Grammar", 0.5))
    private val split = essay.copy(
        rubric = essay.rubric.copy(
            criteria = persistentListOf(essay.rubric.criteria.first(), essay.rubric.criteria.last().copy(subCriteria = halves)),
            descriptors = persistentListOf(essay.rubric.descriptors.first()),
        ),
    )

    private suspend fun PullTestDevice.isNothingSetAside() = world.inStore { setAsideGrades.all() }.isEmpty()

    private suspend fun PullTestDevice.editName() = edit(essay.copy(rubric = essay.rubric.copy(name = "Here")))

    @Test
    fun it_is_applied_with_the_last_page() = listOf(false, true).forEach { isMerged ->
        syncedTest {
            if (isMerged) editName()
            leaveOverlap()
            account.put(split, rev = 4)
            fillLastPage()
            val before = snapshot()
            val afterFirstPage = pullInPages()
            listOf(row(essay.key), row(lost.key), known(essay.key), entry(essay.key), entry(lost.key)).forEach {
                assertEquals(before[it], afterFirstPage[it], it)
            }
            assertEquals(inUse, afterFirstPage[parked(essay.key)])

            val after = snapshot()
            val expected = if (isMerged) split.copy(rubric = split.rubric.copy(name = "Here")) else split
            assertEquals(ContentHash.of(expected), after[row(essay.key)])
            assertEquals(alive(split, 4), after[known(essay.key)])
            assertEquals(PENDING, after[entry(lost.key)])
            assertTrue(setAside(lost.key) in after)
            assertEquals(emptyList(), world.inStore { parkedRows.all() })
            assertEquals(emptyList(), reports, "to wait is no fault")
        }
    }

    /** What is told has happened. */
    @Test
    fun a_merge_that_waits_is_told_with_the_last_page() = syncedTest {
        editName()
        leaveOverlap()
        account.put(split, rev = 4)
        account.put(eve, rev = 1)
        fillLastPage()
        pullFirstPageOnly()
        assertEquals(inUse, snapshot()[parked(essay.key)])
        assertEquals(emptyList(), storedNotices())

        assertEquals(true, pull().getOrNull())
        assertEquals(setOf("aside rubrics~r1", "combined rubrics~r1 (Here)"), notices().map { it.substringBefore(":") }.toSet())
    }

    @Test
    fun a_rubric_that_takes_no_grades_along_is_applied_at_once() = syncedTest {
        val renamed = essay.copy(rubric = essay.rubric.copy(name = "There"))
        leaveOverlap()
        account.put(renamed, rev = 4)
        fillLastPage()
        assertEquals(ContentHash.of(renamed), pullInPages()[row(essay.key)])
    }

    @Test
    fun a_criterion_that_is_back_on_a_later_page_was_never_lost() = listOf(false, true).forEach { isMerged ->
        syncedTest {
            if (isMerged) editName()
            val before = snapshot()
            leaveOverlap()
            account.put(split, rev = 4)
            account.put(eve, rev = 1)
            val transport = PullTransport(world.transport, limit = 1)
            transport.onPageAnswered = { if (it == 1) account.put(essay, rev = 5) }
            assertEquals(true, pull(transport = transport).getOrNull())
            val changed = snapshot().filter { (name, value) -> before[name] != value }
            assertEquals(setOf(row(eve.key), known(eve.key), known(essay.key), "cursor"), changed.keys)
            assertEquals(alive(essay, 5), changed[known(essay.key)])
        }
    }

    @Test
    fun tombstones_of_the_grades_on_a_later_page_count() = syncedTest {
        leaveOverlap()
        account.put(split, rev = 4)
        account.put(eve, rev = 1)
        account.delete(lost.key, rev = 4)
        pullInPages()
        val after = snapshot()
        assertFalse(row(lost.key) in after)
        assertEquals(dead(4), after[known(lost.key)])
        assertFalse(entry(lost.key) in after)
        assertTrue(isNothingSetAside())
    }

    /** Only a living version of the rubric can say that a criterion is gone. */
    @Test
    fun a_deleted_rubric_that_waits_does_not_hold_the_deletion_of_a_grade() = syncedTest {
        edit(lost.copy(levelKey = "l1"))
        leaveOverlap()
        account.delete(essay.key, rev = 4)
        account.put(eve, rev = 1)
        account.delete(lost.key, rev = 4)
        assertEquals(inUse, pullInPages()[parked(essay.key)])
        val after = snapshot()
        assertFalse(row(lost.key) in after)
        // Not by the rubric: its evaluations keep it
        assertTrue(row(essay.key) in after)
        assertEquals(discardedBy(lost.key), after[entry(lost.key)])
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
        assertTrue(isNothingSetAside())
    }

    /** The grade belongs to the new version of its rubric, so it is no fault that its criterion is not here yet. */
    @Test
    fun a_grade_on_a_new_criterion_waits_with_the_rubric() = syncedTest {
        val words = SyncItem.CriterionGrade("e1", ADA, "c2a", "l1")
        leaveOverlap()
        account.batch {
            put(split, rev = 4)
            put(words, rev = 4)
        }
        fillLastPage()
        assertEquals(inUse, pullInPages()[parked(words.key)])
        assertEquals(ContentHash.of(words), snapshot()[row(words.key)])
        assertEquals(emptyList(), reports)
    }

    @Test
    fun a_grade_whose_criterion_nobody_sent_is_reported_with_the_last_page_and_once() = syncedTest {
        // Else the grade would be set aside
        editName()
        val stray = SyncItem.CriterionGrade("e1", ADA, "c9", "l1")
        repeat(2) {
            leaveOverlap()
            if (it == 0) account.put(stray, rev = 4)
            fillLastPage()
            account.put(eve.copy(name = "Eve $it"), rev = 1L + it)
            pullInPages()
            assertEquals(waits(ParkReason.MISSING_PARENT, 4), snapshot()[parked(stray.key)])
            assertEquals(listOf("criterionGrades MISSING_PARENT"), reports)
        }
    }

    @Test
    fun after_an_interruption_the_grades_are_there_and_the_rubric_is_held() = syncedTest {
        leaveOverlap()
        account.put(split, rev = 4)
        account.put(eve, rev = 1)
        val before = snapshot()
        pullFirstPageOnly()
        listOf(row(essay.key), row(lost.key), known(lost.key)).forEach { assertEquals(before[it], snapshot()[it], it) }
        assertTrue(isNothingSetAside())

        val edited = lost.copy(levelKey = "l1")
        editName()
        edit(edited)
        world.worker().push()
        assertEquals(PENDING, snapshot()[entry(essay.key)], "held")

        world.inStore { state.setCursor(account.now + PAGE_OVERLAP) }
        assertEquals(true, pull().getOrNull())
        val merged = split.copy(rubric = split.rubric.copy(name = "Here"))
        assertEquals(ContentHash.of(merged), snapshot()[row(essay.key)])
        assertEquals(listOf(edited), world.inStore { setAsideGrades.all() }.map { it.grade })
    }
}
