package de.felixlf.gradingscale2.entities.sync.notice

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SyncChangeTest {
    private fun rubric(id: String) = RowKey(SyncCollectionType.Rubrics, persistentListOf(id))

    private fun merge(rubricId: String, id: Long) = SyncNotice.RubricCombined(
        id = id,
        subject = rubric(rubricId),
        device = null,
        rubricName = "Oral exam",
        taken = persistentSetOf(),
        overruled = persistentSetOf(),
    )

    private fun setAside(rubricId: String, id: Long, isSeen: Boolean = false) =
        SyncNotice.GradesSetAside(id, rubric(rubricId), null, "Oral exam", persistentListOf(), isSeen)

    private fun levelsGone(rubricId: String, id: Long) =
        SyncNotice.LevelsGone(id, rubric(rubricId), null, "Oral exam", gradeCount = 2)

    private fun scaleGone(rubricId: String, id: Long) =
        SyncNotice.ScaleGone(id, rubric(rubricId), null, "Oral exam", isScaleLocked = false)

    private val deleted = SyncNotice.DeletedElsewhere(
        id = 1,
        subject = rubric("r1"),
        device = null,
        name = "Lena",
        evaluationName = null,
        lostGrades = 3,
        otherLostChanges = 0,
    )
    private val classBack = SyncNotice.ClassIsBack(2, rubric("k"), null, "7b", "Reading test", wasDeletedHere = false)
    private val refused = SyncNotice.NotAccepted(rubric("r9"), "Presentation", null, isDeletion = false, code = "X")

    @Test
    fun a_merge_and_the_grades_it_set_aside_are_one_line() {
        val merge = merge("r1", id = 5)
        val grades = setAside("r1", id = 6)

        val changes = persistentListOf<SyncNotice>(grades, classBack, merge).toSyncChanges()

        assertEquals(2, changes.size)
        assertSame(merge, changes[0].notice)
        assertSame(grades, changes[0].setAside)
        assertSame(classBack, changes[1].notice)
        assertEquals(setOf(5L, 6L), changes[0].idsToConfirm)
    }

    @Test
    fun grades_of_another_rubric_stay_a_line_of_their_own() {
        val other = setAside("r2", id = 6)
        val own = setAside("r1", id = 7)

        // An unrelated notice and the grades of another rubric stand before the match.
        val changes = persistentListOf<SyncNotice>(deleted, other, merge("r1", id = 5), own).toSyncChanges()

        assertEquals(3, changes.size)
        assertNull(changes[0].setAside)
        assertSame(other, changes[1].notice)
        assertSame(other, changes[1].setAside)
        assertSame(own, changes[2].setAside)
    }

    @Test
    fun a_merge_and_the_grades_it_left_without_a_level_are_one_line_in_both_orders() {
        val merge = merge("r1", id = 5)
        val gone = levelsGone("r1", id = 6)

        val goneFirst = persistentListOf<SyncNotice>(gone, classBack, merge).toSyncChanges()
        val mergeFirst = persistentListOf<SyncNotice>(merge, classBack, gone).toSyncChanges()

        listOf(goneFirst, mergeFirst).forEach { changes ->
            assertEquals(listOf(merge, classBack), changes.map { it.notice })
            assertSame(gone, changes[0].levelsGone)
            assertNull(changes[0].setAside)
            assertEquals(setOf(5L, 6L), changes[0].idsToConfirm)
            assertNull(changes[1].levelsGone)
        }
    }

    @Test
    fun a_level_gone_in_another_rubric_stays_a_line_of_its_own() {
        val other = levelsGone("r2", id = 6)
        val own = levelsGone("r1", id = 7)

        // The other rubric stands before the match.
        val changes = persistentListOf<SyncNotice>(other, merge("r1", id = 5), own).toSyncChanges()

        assertEquals(2, changes.size)
        assertSame(other, changes[0].notice)
        assertSame(other, changes[0].levelsGone)
        assertEquals(setOf(6L), changes[0].idsToConfirm)
        assertTrue(changes[0].isToLookAt)
        assertSame(own, changes[1].levelsGone)
        assertEquals(setOf(5L, 7L), changes[1].idsToConfirm)
    }

    @Test
    fun set_aside_grades_and_levels_gone_without_a_merge_are_two_lines() {
        val grades = setAside("r1", id = 4)
        val gone = levelsGone("r1", id = 5)

        val changes = persistentListOf<SyncNotice>(gone, grades).toSyncChanges()

        assertEquals(listOf(gone, grades), changes.map { it.notice })
        assertEquals<List<Set<Long>>>(listOf(setOf(5L), setOf(4L)), changes.map { it.idsToConfirm })
    }

    @Test
    fun a_merge_takes_both_the_set_aside_grades_and_the_levels_gone() {
        val merge = merge("r1", id = 5)
        val grades = setAside("r1", id = 4, isSeen = true)
        val gone = levelsGone("r1", id = 6)

        val change = persistentListOf<SyncNotice>(grades, gone, merge).toSyncChanges().single()

        assertSame(merge, change.notice)
        assertSame(grades, change.setAside)
        assertSame(gone, change.levelsGone)
        assertEquals(setOf(5L, 6L), change.idsToConfirm)
    }

    @Test
    fun a_deleted_scale_is_a_line_of_its_own_beside_every_line_of_its_rubric() {
        val merge = merge("r1", id = 5)
        val grades = setAside("r1", id = 4)
        val levels = levelsGone("r1", id = 6)
        val scale = scaleGone("r1", id = 7)

        val scaleFirst = persistentListOf<SyncNotice>(scale, grades, levels, merge).toSyncChanges()
        val scaleLast = persistentListOf<SyncNotice>(merge, grades, levels, scale).toSyncChanges()

        assertEquals(listOf(scale, merge), scaleFirst.map { it.notice })
        assertEquals(listOf(merge, scale), scaleLast.map { it.notice })
        listOf(scaleFirst, scaleLast).forEach { changes ->
            val line = changes.single { it.notice === scale }
            assertNull(line.setAside)
            assertNull(line.levelsGone)
            assertEquals(setOf(7L), line.idsToConfirm)
            assertTrue(line.isToLookAt)
            assertEquals(setOf(4L, 5L, 6L), changes.single { it.notice === merge }.idsToConfirm)
        }
    }

    @Test
    fun a_deleted_scale_does_not_take_grades_or_levels_of_its_rubric_without_a_merge() {
        val grades = setAside("r1", id = 4)
        val levels = levelsGone("r1", id = 5)
        val scale = scaleGone("r1", id = 6)

        val changes = persistentListOf<SyncNotice>(scale, levels, grades).toSyncChanges()

        assertEquals(listOf(scale, levels, grades), changes.map { it.notice })
        assertEquals<List<Set<Long>>>(listOf(setOf(6L), setOf(5L), setOf(4L)), changes.map { it.idsToConfirm })
    }

    @Test
    fun a_merge_alone_has_no_set_aside_grades() {
        val change = persistentListOf<SyncNotice>(setAside("r2", id = 1), merge("r1", id = 5)).toSyncChanges()[1]

        assertNull(change.setAside)
        assertEquals(setOf(5L), change.idsToConfirm)
        assertTrue(change.isToLookAt)
    }

    @Test
    fun seen_set_aside_grades_alone_are_nothing_to_look_at() {
        val change = persistentListOf<SyncNotice>(setAside("r1", id = 4, isSeen = true)).toSyncChanges().single()

        assertEquals<Set<Long>>(emptySet(), change.idsToConfirm)
        assertFalse(change.isToLookAt)
    }

    @Test
    fun unseen_set_aside_grades_can_be_confirmed() {
        val change = persistentListOf<SyncNotice>(setAside("r1", id = 4)).toSyncChanges().single()

        assertEquals(setOf(4L), change.idsToConfirm)
        assertTrue(change.isToLookAt)
    }

    @Test
    fun a_new_merge_next_to_seen_grades_confirms_the_merge_only() {
        val change = persistentListOf<SyncNotice>(merge("r1", id = 8), setAside("r1", id = 4, isSeen = true)).toSyncChanges().single()

        assertEquals(setOf(8L), change.idsToConfirm)
        assertTrue(change.isToLookAt)
    }

    @Test
    fun a_refused_change_has_no_id_but_is_something_to_look_at() {
        val change = persistentListOf<SyncNotice>(refused).toSyncChanges().single()

        assertEquals<Set<Long>>(emptySet(), change.idsToConfirm)
        assertTrue(change.isToLookAt)
    }

    @Test
    fun the_other_kinds_are_confirmed_by_their_id_and_keep_their_order() {
        val changes = persistentListOf<SyncNotice>(classBack, deleted, refused).toSyncChanges()

        assertEquals(listOf(classBack, deleted, refused), changes.map { it.notice })
        assertEquals<List<Set<Long>>>(listOf(setOf(2L), setOf(1L), emptySet()), changes.map { it.idsToConfirm })
    }

    @Test
    fun printing_a_change_prints_no_name() {
        val change = persistentListOf<SyncNotice>(deleted).toSyncChanges().single()

        assertEquals("SyncChange($deleted)", change.toString())
        assertFalse("Lena" in change.toString())
    }

    @Test
    fun a_rubric_that_is_back_is_a_line_of_its_own_beside_the_merge_of_the_same_rubric() {
        val back = SyncNotice.RubricIsBack(8, rubric("r1"), null, "Oral exam", "Reading test", DeletedWhere.ELSEWHERE)
        val merge = merge("r1", id = 5)
        val grades = setAside("r1", id = 6)

        val changes = persistentListOf<SyncNotice>(back, grades, merge).toSyncChanges()

        assertEquals(listOf<SyncNotice>(back, merge), changes.map { it.notice })
        assertEquals(setOf(8L), changes.first().idsToConfirm)
        assertEquals(setOf(5L, 6L), changes.last().idsToConfirm)
        assertEquals("RubricIsBack(Rubrics)", "$back")
    }
}
