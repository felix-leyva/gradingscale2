package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncGroup
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FirstSyncOutlineTest {
    @Test
    fun the_totals_count_each_row_of_both_sides_once_and_no_row_nobody_can_read_or_has_deleted() {
        val account = AccountFixtures.account(
            SetupFixtures.scale("a", SetupFixtures.g("1", 0.5)),
            AccountFixtures.tombstone(key(SyncCollectionType.Students, "gone")),
            AccountFixtures.unreadable(key(SyncCollectionType.Students, "newer")),
        )
        val stored = listOf(
            key(SyncCollectionType.GradeScales, "a"),
            key(SyncCollectionType.Students, "ada"),
            key(SyncCollectionType.Evaluations, "e"),
        )

        val outline = FirstSyncOutline.of("uid-1", SetupDirection.Combine, stored, account)

        assertEquals(
            mapOf(SyncGroup.Scales to 2, SyncGroup.ClassesAndPupils to 1, SyncGroup.EvaluationsAndGrades to 1),
            outline.totals.toMap(),
        )
    }

    @Test
    fun the_direction_is_that_of_the_work_of_the_teacher() {
        fun directionOf(here: Boolean, inAccount: Boolean, hasRows: Boolean) =
            FirstSyncOutline.directionOf(here, inAccount, hasRows)

        assertEquals(SetupDirection.Combine, directionOf(here = true, inAccount = true, hasRows = true))
        assertEquals(SetupDirection.Upload, directionOf(here = true, inAccount = false, hasRows = true))
        assertEquals(SetupDirection.Upload, directionOf(here = true, inAccount = false, hasRows = false))
        assertEquals(SetupDirection.Download, directionOf(here = false, inAccount = true, hasRows = true))
        assertEquals(SetupDirection.Download, directionOf(here = false, inAccount = false, hasRows = true))
        assertEquals(SetupDirection.Upload, directionOf(here = false, inAccount = false, hasRows = false))
    }

    @Test
    fun only_the_owner_of_the_outline_gets_it() {
        val outlines = FirstSyncOutlines()
        val outline = FirstSyncOutline.of("uid-1", SetupDirection.Upload, emptyList(), AccountFixtures.account())
        assertNull(outlines.of("uid-1"))

        outlines.record(outline)

        assertEquals(outline, outlines.of("uid-1"))
        assertNull(outlines.of("uid-2"))
    }
}
