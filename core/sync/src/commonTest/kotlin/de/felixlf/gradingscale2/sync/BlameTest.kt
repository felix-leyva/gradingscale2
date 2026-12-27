package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class BlameTest {
    private fun row(id: String, collection: SyncCollectionType = SyncCollectionType.Students, hash: String? = "hash") =
        FrozenRow(RowKey(collection, persistentListOf(id)), rev = 1, hash = hash)

    private fun accused(vararg rows: FrozenRow) = rows.fold(Blame(), Blame::accused)

    private val upserts = RowGroup(SyncCollectionType.Students, isDeletion = false)
    private val deletions = RowGroup(SyncCollectionType.Students, isDeletion = true)

    @Test
    fun a_row_is_proven_bad_by_an_accepted_row_of_its_group_before_or_after() {
        val ana = row("ana")
        val other = listOf(row("k1", SyncCollectionType.Classes), row("ben", hash = null))

        assertEquals(emptyList(), accused(ana).accepted(other).proven)
        assertEquals(listOf(ana), accused(ana).accepted(other + row("cem")).proven)
        assertEquals(listOf(ana), Blame().accepted(listOf(row("cem"))).accused(ana).proven)
    }

    @Test
    fun a_group_is_closed_after_three_accused_rows_without_an_accepted_one() {
        val deletion = row("x", hash = null)
        val two = accused(row("a"), deletion, row("b"))
        assertEquals(emptySet(), two.closedGroups)

        val three = two.accused(row("c"))
        assertEquals(setOf(upserts), three.closedGroups)
        assertEquals(emptySet(), three.accepted(listOf(row("d"))).closedGroups)
        assertEquals(setOf(upserts), three.accepted(listOf(row("d", hash = null))).closedGroups)
        assertEquals(listOf(false, true), listOf(2, 3).map(Blame::isGeneralFault))
    }

    @Test
    fun ten_accused_rows_are_enough_for_one_run() {
        val rows = (1..10).map { row("s$it") }
        val nine = accused(*rows.dropLast(1).toTypedArray())

        assertEquals(false, nine.isExhausted)
        assertEquals(true, nine.accused(rows.last()).isExhausted)
        assertEquals(true, rows.fold(nine.accused(rows.last()), Blame::settled).isExhausted, "failed ones count too")
    }

    @Test
    fun a_settled_row_stays_left_out_and_an_acquitted_one_goes_again() {
        val (ana, ben) = listOf(row("ana"), row("ben"))
        val both = accused(ana, ben)
        assertEquals(setOf(ana.key, ben.key), both.leftOut)

        assertEquals(listOf(ben), both.settled(ana).open)
        assertEquals(setOf(ana.key, ben.key), both.settled(ana).leftOut)
        assertEquals(listOf(ben), both.acquitted(ana).open)
        assertEquals(setOf(ben.key), both.acquitted(ana).leftOut)
    }

    @Test
    fun only_a_row_that_was_tried_again_fails_for_good() {
        val (ana, ben) = listOf(row("ana"), row("ben"))
        val sut = Blame().retried(listOf(ana.key), upserts)

        assertEquals("REFUSED", sut.codeOf(ana))
        assertEquals("REFUSED_UPSERT", sut.codeOf(ben))
        assertEquals("REFUSED_DELETE", sut.codeOf(ben.copy(hash = null)))
    }

    @Test
    fun each_group_has_five_retries_per_run() {
        val sut = Blame().retried(listOf(row("a").key, row("b").key), upserts).retried(listOf(row("c").key), upserts)

        assertEquals(5, Blame().retriesLeft(upserts))
        assertEquals(2, sut.retriesLeft(upserts))
        assertEquals(5, sut.retriesLeft(deletions))
    }
}
