package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlin.test.Test
import kotlin.test.assertEquals

/** Line 0 of the merge table. */
class KnownRevisionRuleTest {
    private val everyEntry = ParkReason.entries + null

    private fun assertCheck(
        expected: RevisionCheck,
        rev: Long?,
        knownRev: Long?,
        parkedAs: ParkReason? = null,
        isNewerSchema: Boolean = false,
        isTombstone: Boolean = false,
    ) = assertEquals(
        expected,
        KnownRevisionRule.check(rev, knownRev, parkedAs, isNewerSchema, isTombstone),
        "$rev after $knownRev, parked as $parkedAs, newer schema: $isNewerSchema, tombstone: $isTombstone",
    )

    @Test
    fun a_higher_revision_is_due() = everyEntry.forEach { assertCheck(RevisionCheck.DUE, rev = 6, knownRev = 5, parkedAs = it) }

    @Test
    fun a_lower_revision_is_outdated() = everyEntry.forEach {
        assertCheck(RevisionCheck.OUTDATED, rev = 4, knownRev = 5, parkedAs = it)
        assertCheck(RevisionCheck.OUTDATED, rev = 4, knownRev = 5, parkedAs = it, isNewerSchema = true)
    }

    @Test
    fun the_same_revision_is_known() {
        assertCheck(RevisionCheck.KNOWN, rev = 5, knownRev = 5)
        assertCheck(RevisionCheck.KNOWN, rev = 5, knownRev = 5, isNewerSchema = true)
    }

    @Test
    fun the_same_revision_is_due_while_it_is_parked() = (ParkReason.entries - ParkReason.NEWER_SCHEMA).forEach {
        assertCheck(RevisionCheck.DUE, rev = 5, knownRev = 5, parkedAs = it)
        assertCheck(RevisionCheck.DUE, rev = 5, knownRev = 5, parkedAs = it, isNewerSchema = true)
    }

    @Test
    fun a_row_of_a_newer_schema_is_due_again_once_this_app_knows_it() {
        assertCheck(RevisionCheck.KNOWN, rev = 5, knownRev = 5, parkedAs = ParkReason.NEWER_SCHEMA, isNewerSchema = true)
        assertCheck(RevisionCheck.DUE, rev = 5, knownRev = 5, parkedAs = ParkReason.NEWER_SCHEMA, isNewerSchema = false)
    }

    /** The row may have been made again here since. */
    @Test
    fun a_tombstone_is_never_due_at_the_known_revision() {
        everyEntry.forEach { parkedAs ->
            val expected = if (parkedAs == null) RevisionCheck.KNOWN else RevisionCheck.DELETED_BEFORE
            assertCheck(expected, rev = 5, knownRev = 5, parkedAs = parkedAs, isTombstone = true)
            assertCheck(RevisionCheck.DUE, rev = 6, knownRev = 5, parkedAs = parkedAs, isTombstone = true)
            assertCheck(RevisionCheck.OUTDATED, rev = 4, knownRev = 5, parkedAs = parkedAs, isTombstone = true)
        }
        val newer = ParkReason.NEWER_SCHEMA
        assertCheck(RevisionCheck.KNOWN, rev = 5, knownRev = 5, parkedAs = newer, isNewerSchema = true, isTombstone = true)
    }

    @Test
    fun a_row_nobody_can_compare_is_due() {
        assertCheck(RevisionCheck.DUE, rev = null, knownRev = 5)
        assertCheck(RevisionCheck.DUE, rev = 1, knownRev = null)
        assertCheck(RevisionCheck.DUE, rev = null, knownRev = null)
    }
}
