package de.felixlf.gradingscale2.db

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PullProblem
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Which rubrics a pull reports to the screens that are open (#122). Both samples are stored: r1 (Essay) and r2 (Talk). */
class RubricArrivalTest {
    private val essay = SyncRowSamples.rubric
    private val talk = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)
    private val essayArrived = RubricArrival("r1", "laptop")
    private val talkArrived = RubricArrival("r2", "laptop")

    private fun SyncItem.Rubric.named(name: String) = copy(rubric = rubric.copy(name = name))

    private suspend fun PullTestDevice.pullOf(vararg items: SyncItem, rev: Long = 4) {
        account.put(items.toList(), rev)
        assertPull()
    }

    @Test
    fun a_changed_rubric_is_reported_with_its_device_and_an_unchanged_one_is_not() = syncedTest {
        pullOf(talk, essay.named("There"))

        assertEquals(listOf(essayArrived), arrivals)
    }

    @Test
    fun a_merge_that_takes_something_is_reported() = syncedTest {
        edit(essay.named("Here"))

        pullOf(essay.copy(rubric = essay.rubric.copy(subject = "French")))

        assertEquals(listOf(essayArrived), arrivals)
    }

    @Test
    fun a_merge_that_keeps_all_of_this_device_is_not() = syncedTest {
        edit(essay.named("Here"))

        pullOf(essay.named("There"))

        assertEquals(emptyList(), arrivals)
    }

    /** As the own change comes back, and as another device writes what is here already. */
    @Test
    fun the_same_content_again_is_not() = syncedTest {
        edit(talk.named("Both"))

        pullOf(essay, talk.named("Both"))

        assertEquals(emptyList(), arrivals)
    }

    @Test
    fun another_place_in_the_list_or_another_source_is_not() = syncedTest {
        pullOf(essay.copy(sortKey = 99, sourceShareId = null))

        assertEquals(emptyList(), arrivals)
    }

    @Test
    fun a_new_and_a_deleted_rubric_are_not() = syncedTest {
        val onlyCriterion = persistentListOf(Criterion("z1", "Z", 1.0))
        val unused = SyncItem.Rubric(
            SyncRowSamples.rubric2.copy(id = "r3", criteria = onlyCriterion, descriptors = persistentListOf()),
            sortKey = 40,
        )
        account.put(unused, rev = 1)
        account.delete(essay.key, rev = 4)
        assertPull()

        assertEquals(emptyList(), arrivals)
    }

    /** The criterion of the pulled r2 belongs to r1, so it fails after the row of the rubric is written. */
    @Test
    fun a_refused_rubric_is_not_and_the_one_beside_it_is() = syncedTest {
        pullOf(refusedTalk(), essay.named("There"))

        assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(talk.key)])
        assertEquals(ContentHash.of(talk), snapshot()[row(talk.key)])
        assertEquals(listOf(essayArrived), arrivals)
    }

    @Test
    fun a_page_that_is_undone_reports_nothing_until_it_is_written() = syncedTest {
        account.put(essay.named("There"), rev = 4)
        world.driver.failOn = "UPDATE sync_state"

        assertEquals(PullProblem.NotStored.left(), pull())
        assertEquals(emptyList(), arrivals)

        world.driver.failOn = null
        assertPull()
        assertEquals(listOf(essayArrived), arrivals)
    }

    @Test
    fun a_rubric_that_waits_for_the_last_page_is_reported_once_and_with_it() = syncedTest {
        val onlyFirst = persistentListOf(essay.rubric.criteria.first().copy(weight = 1.0))
        val split = essay.copy(rubric = essay.rubric.copy(criteria = onlyFirst, descriptors = persistentListOf()))
        leaveOverlap()
        account.put(split, rev = 4)
        fillLastPage()

        pullFirstPageOnly()
        assertEquals(waits(ParkReason.IN_USE, 4), snapshot()[parked(essay.key)])
        assertEquals(emptyList(), arrivals)

        assertEquals(true.right(), pull())
        assertEquals(listOf(essayArrived), arrivals)
    }

    /** A screen reads the rubric when it hears of it, so it must not hear of it before the commit. */
    @Test
    fun a_rubric_is_reported_after_its_page_is_committed() = syncedTest {
        val transactionsWhenTold = mutableListOf<Any?>()
        onArrival = { transactionsWhenTold += world.driver.currentTransaction() }

        pullOf(talk.named("There"))

        assertEquals(listOf<Any?>(null), transactionsWhenTold)
    }

    @Test
    fun a_listener_that_throws_does_not_end_the_pull_or_silence_the_next_one() = syncedTest {
        onArrival = { error("A screen failed on Ana") }

        pullOf(talk.named("There"), essay.named("There"))

        assertEquals(setOf(essayArrived, talkArrived), arrivals.toSet())
        assertEquals(ContentHash.of(essay.named("There")), snapshot()[row(essay.key)])
    }

    /** r2 needs the grades of g1 as its levels and gets a copy of them; r1 has its own levels. */
    @Test
    fun a_rubric_that_keeps_the_levels_of_a_deleted_scale_is_reported_with_the_deleting_device() = syncedTest {
        deleteScaleOnServer(by = "tablet")
        assertPull()

        assertEquals(listOf(RubricArrival("r2", "tablet")), arrivals)
    }

    @Test
    fun a_rubric_changed_twice_in_one_page_is_reported_once_with_the_first_device() = syncedTest {
        account.put(talk.named("There"), rev = 4)
        deleteScaleOnServer(by = "tablet")
        assertPull()

        assertEquals(listOf(talkArrived), arrivals)
    }

    @Test
    fun a_refused_write_does_not_name_the_device_of_a_later_one() = syncedTest {
        account.put(refusedTalk(), rev = 4)
        deleteScaleOnServer(by = "tablet")
        assertPull()

        assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(talk.key)])
        assertEquals(listOf(RubricArrival("r2", "tablet")), arrivals)
    }

    @Test
    fun a_pull_that_is_cancelled_while_its_page_is_committed_still_reports_it() = syncedTest {
        account.put(essay.named("There"), rev = 4)
        var returned = false

        coroutineScope {
            val round = launch(start = CoroutineStart.LAZY) {
                pull()
                returned = true
            }
            world.driver.onWrite = { _, sql -> if ("UPDATE sync_state" in sql) round.cancel() }
            round.start()
        }

        assertEquals(listOf(essayArrived), arrivals)
        assertEquals(ContentHash.of(essay.named("There")), snapshot()[row(essay.key)])
        assertFalse(returned, "the cancellation is passed on")
    }

    @Test
    fun a_pull_that_is_cancelled_before_its_page_is_applied_writes_and_reports_nothing() = syncedTest {
        account.put(essay.named("There"), rev = 4)
        val transport = PullTransport(world.transport)

        coroutineScope {
            val round = launch(start = CoroutineStart.LAZY) { pull(transport = transport) }
            transport.onPageAnswered = { round.cancel() }
            round.start()
        }

        assertEquals(emptyList(), arrivals)
        assertEquals(ContentHash.of(essay), snapshot()[row(essay.key)])
    }

    /** Its criterion belongs to r1. */
    private fun refusedTalk(): SyncItem.Rubric {
        val ofTheEssay = persistentListOf(essay.rubric.criteria.last().copy(weight = 1.0))
        return talk.copy(rubric = talk.rubric.copy(name = "Refused", criteria = ofTheEssay, descriptors = persistentListOf()))
    }

    private fun PullTestDevice.deleteScaleOnServer(by: String) = account.batch {
        listOf("g1a", "g1b").forEach { delete(key(SyncCollectionType.Grades, it), rev = 4, by = by) }
        delete(SyncRowSamples.scale.key, rev = 4, by = by)
    }
}
