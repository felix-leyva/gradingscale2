package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncPart
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncGroup
import de.felixlf.gradingscale2.entities.sync.store.SetupCount
import kotlinx.collections.immutable.persistentMapOf
import kotlin.test.Test
import kotlin.test.assertEquals

class FirstSyncTallyTest {
    private val outline = FirstSyncOutline(
        uid = "uid-1",
        direction = SetupDirection.Upload,
        totals = persistentMapOf(SyncGroup.Scales to 4, SyncGroup.ClassesAndPupils to 3),
    )

    @Test
    fun the_parts_are_the_groups_in_the_order_of_the_screen_with_their_collections_added_up() {
        val progress = FirstSyncTally(outline).progressOf(
            hasEpoch = false,
            counts = listOf(
                count(SyncCollectionType.RosterRows, done = 5),
                count(SyncCollectionType.Students, done = 1),
                count(SyncCollectionType.Grades, done = 2),
                count(SyncCollectionType.GradeScales, done = 1),
                count(SyncCollectionType.ClassMembers, done = 1),
            ),
        )

        assertEquals(SetupDirection.Upload, progress.direction)
        assertEquals(
            listOf(
                FirstSyncPart(SyncGroup.Scales, done = 3, total = 4),
                FirstSyncPart(SyncGroup.Rubrics, done = 0, total = 0),
                FirstSyncPart(SyncGroup.ClassesAndPupils, done = 2, total = 3),
                FirstSyncPart(SyncGroup.EvaluationsAndGrades, done = 0, total = 0),
            ),
            progress.parts,
        )
    }

    /** A done row which the teacher edits waits again. */
    @Test
    fun what_was_done_does_not_go_back_and_never_passes_the_total() {
        val tally = FirstSyncTally(outline)
        fun doneOfScales(done: Int) = tally.progressOf(false, listOf(count(SyncCollectionType.Grades, done))).parts.first().done

        assertEquals(listOf(3, 3, 4, 4), listOf(doneOfScales(3), doneOfScales(1), doneOfScales(9), doneOfScales(2)))
    }

    @Test
    fun after_a_restart_a_total_is_known_only_with_the_epoch() {
        val tally = FirstSyncTally(outline = null)
        val counts = listOf(count(SyncCollectionType.Students, done = 2, waiting = 3))

        val before = tally.progressOf(hasEpoch = false, counts = counts)
        assertEquals(SetupDirection.Combine, before.direction)
        assertEquals(listOf<Int?>(null, null, null, null), before.parts.map { it.total })
        assertEquals(listOf(0, 0, 2, 0), before.parts.map { it.done })

        val after = tally.progressOf(hasEpoch = true, counts = counts)
        assertEquals(listOf<Int?>(0, 0, 5, 0), after.parts.map { it.total })
        assertEquals(listOf(0, 0, 2, 0), after.parts.map { it.done })
    }

    private fun count(collection: SyncCollectionType, done: Int, waiting: Int = 0) = SetupCount(collection, done, waiting)
}
