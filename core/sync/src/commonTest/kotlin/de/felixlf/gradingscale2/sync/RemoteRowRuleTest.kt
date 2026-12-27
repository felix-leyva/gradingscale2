package de.felixlf.gradingscale2.sync

import kotlin.test.Test
import kotlin.test.assertEquals

/** The merge table of §7.1 with all inputs. Line 0 is in [KnownRevisionRuleTest]. */
class RemoteRowRuleTest {
    private fun assertRule(expected: RemoteRowAction, isTombstone: Boolean, isUnsent: Boolean, isStored: Boolean) =
        assertEquals(expected, RemoteRowRule.decide(isTombstone, isUnsent, isStored), "$isTombstone $isUnsent $isStored")

    @Test
    fun line_1_a_clean_row_takes_an_upsert_whether_it_is_here_or_not() = listOf(true, false).forEach {
        assertRule(RemoteRowAction.WRITE, isTombstone = false, isUnsent = false, isStored = it)
    }

    @Test
    fun line_2_a_clean_row_is_deleted_whether_it_is_here_or_not() = listOf(true, false).forEach {
        assertRule(RemoteRowAction.DELETE, isTombstone = true, isUnsent = false, isStored = it)
    }

    @Test
    fun line_3_an_unsent_change_wins_over_an_upsert() =
        assertRule(RemoteRowAction.KEEP_LOCAL, isTombstone = false, isUnsent = true, isStored = true)

    @Test
    fun line_4_delete_wins_over_an_unsent_change() =
        assertRule(RemoteRowAction.DELETE_AND_DISCARD, isTombstone = true, isUnsent = true, isStored = true)

    @Test
    fun line_5_an_unsent_deletion_wins_over_an_upsert() =
        assertRule(RemoteRowAction.KEEP_DELETED, isTombstone = false, isUnsent = true, isStored = false)

    @Test
    fun line_6_both_deleted_it() =
        assertRule(RemoteRowAction.SETTLE, isTombstone = true, isUnsent = true, isStored = false)
}
