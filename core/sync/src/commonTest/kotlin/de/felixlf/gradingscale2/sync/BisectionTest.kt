package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BisectionTest {
    private val rows = (0 until 100).map { RowKey(SyncCollectionType.Students, persistentListOf("s$it")) }

    /** After the refusal that blames nothing. */
    private val afterFirst = Bisection().refused(rows)

    private class Trial(val accused: List<RowKey>, val refused: Int, val accepted: Int)

    /** Sends [rows] to a server that refuses each batch with one of [bad], as the loop does. */
    private fun split(bad: Set<RowKey>): Trial {
        var sut = Bisection()
        var pending = rows
        val accused = mutableListOf<RowKey>()
        var refused = 0
        var accepted = 0
        while (true) {
            val batch = pending.filter { sut.candidates?.contains(it) != false }.take(sut.maxRows)
            if (batch.isEmpty()) return Trial(accused, refused, accepted)
            when {
                batch.none(bad::contains) -> {
                    accepted++
                    pending = pending - batch.toSet()
                    sut = sut.accepted(batch)
                }
                batch.size == 1 && sut.hasRefusal -> {
                    refused++
                    accused += batch
                    pending = pending - batch.toSet()
                    sut = sut.accused()
                }
                else -> {
                    refused++
                    sut = sut.refused(batch)
                }
            }
        }
    }

    @Test
    fun one_bad_row_at_any_place_among_100_is_found_with_few_batches() {
        val trials = rows.map { bad -> split(setOf(bad)).also { assertEquals(listOf(bad), it.accused) } }

        assertEquals(8, trials.maxOf { it.refused })
        assertEquals(8, trials.maxOf { it.accepted })
        assertEquals(12, trials.maxOf { it.refused + it.accepted })
    }

    @Test
    fun every_one_of_several_bad_rows_is_found_and_no_other() {
        listOf(setOf(0, 1), setOf(0, 99), setOf(49, 50), setOf(3, 4, 5, 98)).forEach { places ->
            assertEquals(places, split(places.map(rows::get).toSet()).accused.map(rows::indexOf).toSet())
        }
        assertEquals(0, split(emptySet()).refused)
    }

    @Test
    fun the_first_refusal_changes_nothing_and_the_next_one_halves() {
        assertEquals(listOf(false, true), listOf(Bisection().hasRefusal, afterFirst.hasRefusal))
        assertEquals(false, afterFirst.hasSuspects)
        assertEquals(null, afterFirst.candidates)
        assertEquals(500, afterFirst.maxRows)

        val second = afterFirst.refused(rows)
        assertTrue(second.hasSuspects)
        assertEquals(rows.take(50).toSet(), second.candidates)
        assertEquals(500, second.maxRows)
        assertEquals(rows.take(1).toSet(), second.refused(rows.take(3)).candidates)
    }

    @Test
    fun after_an_accepted_half_the_rest_is_halved_until_nothing_is_suspected() {
        val rest = afterFirst.refused(rows.take(4)).accepted(rows.take(2))
        assertEquals(setOf(rows[2]), rest.candidates)

        val last = rest.accepted(listOf(rows[2]))
        assertEquals(setOf(rows[3]), last.candidates)
        assertEquals(afterFirst, last.accepted(listOf(rows[3])))
    }

    @Test
    fun after_an_accusation_one_row_of_all_goes_alone_until_one_is_accepted() {
        val sut = afterFirst.refused(rows.take(1)).accused()

        assertEquals(null, sut.candidates)
        assertEquals(1, sut.maxRows)
        assertEquals(sut, sut.accused())
        assertEquals(afterFirst, sut.accepted(rows.take(1)))
        assertEquals(sut, sut.refused(rows.take(1)).withoutSuspects(), "still alone")
    }
}
