package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

class RowChangeTest {
    private val ana = SyncItem.Student(id = "s1", name = "Ana", sortKey = 1)
    private val present = LocalRow.Present(ana)
    private val hash = ContentHash.of(ana)

    private fun known(hash: String?, isDeleted: Boolean = false) =
        KnownRow(ana.key, rev = 3, isDeleted = isDeleted, hash = hash, base = null)

    private fun assertUpsert(known: KnownRow?) {
        val change = assertIs<RowChange.Upsert>(RowChange.between(present, known))
        assertSame(ana, change.item)
        assertEquals(hash, change.hash)
    }

    @Test
    fun a_row_the_server_never_had_is_sent() = assertUpsert(known = null)

    @Test
    fun other_content_is_sent() = assertUpsert(known(ContentHash.of(ana.copy(name = "Anna"))))

    @Test
    fun content_the_server_has_unreadable_is_overwritten() = assertUpsert(known(hash = null))

    /** Undo of a deletion that arrived: the content is the same, but the server has a tombstone. */
    @Test
    fun a_row_deleted_on_the_server_is_sent_even_with_an_equal_hash() = assertUpsert(known(hash, isDeleted = true))

    @Test
    fun the_same_content_is_not_sent() = assertEquals(RowChange.Nothing, RowChange.between(present, known(hash)))

    @Test
    fun a_row_gone_here_is_deleted_only_if_the_server_has_it() {
        assertEquals(RowChange.Delete, RowChange.between(LocalRow.Gone, known(hash)))
        assertEquals(RowChange.Delete, RowChange.between(LocalRow.Gone, known(hash = null)))
        assertEquals(RowChange.Nothing, RowChange.between(LocalRow.Gone, known(hash = null, isDeleted = true)))
        assertEquals(RowChange.Nothing, RowChange.between(LocalRow.Gone, known = null))
    }

    @Test
    fun a_damaged_row_is_no_deletion() = listOf(null, known(hash), known(hash = null, isDeleted = true)).forEach {
        assertEquals(RowChange.Damaged, RowChange.between(LocalRow.Damaged, it))
    }
}
