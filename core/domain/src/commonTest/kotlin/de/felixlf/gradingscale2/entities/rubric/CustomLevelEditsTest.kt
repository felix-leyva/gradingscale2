package de.felixlf.gradingscale2.entities.rubric

import arrow.core.None
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.grundschule
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.kmk
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.levels
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.startHundredths
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CustomLevelEditsTest {

    private class IdCounter {
        var calls: Int = 0
            private set

        fun next(): String {
            calls += 1
            return "new$calls"
        }
    }

    private fun add(levels: PersistentList<CustomLevel>, scale: GradeScale, ids: IdCounter = IdCounter()) =
        CustomLevelEdits.addLevel(levels, scale, ids::next, "New level")

    private fun addOrFail(levels: PersistentList<CustomLevel>, scale: GradeScale) =
        add(levels, scale).getOrNull() ?: error("expected a level to be added to $levels")

    private fun singlePointLevels(): PersistentList<CustomLevel> =
        (100 downTo 0).map { start -> CustomLevel(id = "p$start", name = "P$start", startPercent = start / 100.0) }.toPersistentList()

    @Test
    fun addLevel_emptyList_createsSingleLevelAtZero() {
        val ids = IdCounter()

        val result = CustomLevelEdits.addLevel(persistentListOf(), kmk, ids::next, "Level 1").getOrNull()

        assertEquals<List<CustomLevel>?>(listOf(CustomLevel(id = "new1", name = "Level 1", startPercent = 0.0)), result)
        assertEquals(1, ids.calls)
        assertTrue(CustomLevelEdits.canAddLevel(persistentListOf()))
    }

    @Test
    fun addLevel_splitsWidestLevel_atNearestGradeStart() {
        val kmkPreset = levels(80, 60, 40, 0)

        val kmkResult = addOrFail(kmkPreset, kmk)

        assertEquals(listOf(80, 60, 40, 20, 0), kmkResult.startHundredths())
        assertEquals(CustomLevel(id = "new1", name = "New level", startPercent = 0.2), kmkResult[3])
        assertEquals(kmkPreset, kmkResult.removingAt(3))

        val single = levels(0)
        val grundschuleResult = addOrFail(single, grundschule)

        assertEquals(listOf(50, 0), grundschuleResult.startHundredths())
        assertEquals("new1", grundschuleResult[0].id)
        assertEquals(single[0], grundschuleResult[1])
    }

    @Test
    fun addLevel_widthTie_picksFirstLevel() {
        // Widths 20 (80–100) vs 19 elsewhere: the first, widest level is split at 90 (midpoint 90.5).
        val result = addOrFail(levels(80, 60, 40, 20, 0), kmk)

        assertEquals(listOf(90, 80, 60, 40, 20, 0), result.startHundredths())
        assertEquals("new1", result[0].id)
    }

    @Test
    fun addLevel_exactWidthTie_keepsFirstOfEqualWidths() {
        // 51–100 and 1–50 are both 49 steps wide: the first is split (midpoint 76 → 75); 0–0 is a distractor.
        val tied = addOrFail(levels(51, 1, 0), kmk)
        assertEquals(listOf(75, 51, 1, 0), tied.startHundredths())

        // 51–100 (49) vs 0–50 (50): the strictly wider last level is split (midpoint 25.5 → closest start 23).
        val lastWider = addOrFail(levels(51, 0), grundschule)
        assertEquals(listOf(51, 23, 0), lastWider.startHundredths())
    }

    @Test
    fun addLevel_cutDistanceTie_picksHigherStart() {
        // Widest 4–100, midpoint 52.5: 50 and 55 are equally close, the higher (earlier, best first) wins.
        val result = addOrFail(levels(4, 0), kmk)

        assertEquals(listOf(55, 4, 0), result.startHundredths())
    }

    @Test
    fun addLevel_cutPrefersCloserStartOverEarlierOne() {
        // Widest 0–100 (midpoint 50.5) on KMK: 50 beats 55 (distance 0.5 vs 4.5) although 55 comes first.
        val result = addOrFail(levels(0), kmk)

        assertEquals(listOf(50, 0), result.startHundredths())
    }

    @Test
    fun addLevel_noGradeStartInside_roundsMidpointHalfUp() {
        val result = addOrFail(levels(81, 67, 50, 37, 23, 0), grundschule)

        assertEquals(listOf(81, 67, 50, 37, 23, 12, 0), result.startHundredths())
        assertEquals("new1", result[5].id)
    }

    @Test
    fun addLevel_gradeStartsAtBoundsOfWidest_onlyUpperBoundCounts() {
        // Widest 23–49: the grade start 23 equals its lower bound and is excluded, so the midpoint 36.5 → 37 is used.
        val lowerBound = addOrFail(levels(92, 81, 67, 50, 23, 0), grundschule)
        assertEquals(listOf(92, 81, 67, 50, 37, 23, 0), lowerBound.startHundredths())

        // Widest 0–50 on a 50 % / 0 % scale: the start 50 is its inclusive upper bound and the only candidate.
        val upperBound = addOrFail(levels(51, 0), ShippedScaleFixtures.scaleWithGrades(2))
        assertEquals(listOf(51, 50, 0), upperBound.startHundredths())

        // Widest 50–100 (midpoint 75.5): 81 (5.5 away) beats 67 (8.5) and 92 (16.5).
        val closest = addOrFail(levels(50, 0), grundschule)
        assertEquals(listOf(81, 50, 0), closest.startHundredths())
    }

    @Test
    fun addLevel_allSinglePoint_returnsNone_withoutCallingNewId() {
        val ids = IdCounter()
        val full = singlePointLevels()

        assertEquals(None, add(full, kmk, ids))
        assertFalse(CustomLevelEdits.canAddLevel(full))
        assertEquals(0, ids.calls)

        val oneDoubleWidth = full.removingAt(1) // 99 removed → level 98 spans 98–99
        val ids2 = IdCounter()
        val result = add(oneDoubleWidth, kmk, ids2).getOrNull()

        assertTrue(CustomLevelEdits.canAddLevel(oneDoubleWidth))
        assertEquals(1, ids2.calls)
        assertEquals(101, result?.size)
        assertEquals(0.99, result?.get(1)?.startPercent)
    }

    @Test
    fun addLevel_invalidList_usesClampedWidths() {
        // Clamped widths: 81–100 (19), 85–85 (0), 30–84 (54), 0–29 (29) → level 3 is split at 50 (closest to 57.5).
        val invalid = addOrFail(levels(81, 85, 30, 0), grundschule)
        assertEquals(listOf(81, 85, 50, 30, 0), invalid.startHundredths())

        // A raw 1.2 start clamps to 100–100 (0 wide); 0–99 is split instead.
        val aboveMaximum = addOrFail(levels(120, 0), grundschule)
        assertEquals(listOf(120, 50, 0), aboveMaximum.startHundredths())
    }

    @Test
    fun addThenRemove_roundTripsToOriginal() {
        val cases = listOf(
            persistentListOf<CustomLevel>() to kmk,
            levels(0) to grundschule,
            levels(81, 50, 23, 0) to grundschule,
            levels(80, 60, 40, 0) to kmk,
            levels(4, 0) to kmk,
        )
        cases.forEach { (original, scale) ->
            val added = addOrFail(original, scale)
            assertEquals(original, CustomLevelEdits.removeLevel(added, "new1"), "round trip of $original")
        }
        assertEquals(listOf(81, 67, 50, 23, 0), addOrFail(levels(81, 50, 23, 0), grundschule).startHundredths())
    }

    @Test
    fun removeLevel_reanchorsNewLastAtZero() {
        val original = levels(81, 50, 23, 0)

        assertEquals(listOf(81, 50, 0), CustomLevelEdits.removeLevel(original, "id4").startHundredths())
        assertEquals(listOf("id1", "id2", "id3"), CustomLevelEdits.removeLevel(original, "id4").map { it.id })
        assertEquals(listOf(50, 23, 0), CustomLevelEdits.removeLevel(original, "id1").startHundredths())
        assertEquals(listOf("id1", "id3", "id4"), CustomLevelEdits.removeLevel(original, "id2").map { it.id })
        assertEquals(persistentListOf(), CustomLevelEdits.removeLevel(levels(0), "id1"))
        assertSame(original, CustomLevelEdits.removeLevel(original, "unknown"))

        // A last level that does not start at 0 (external data) is re-anchored too.
        assertEquals(listOf(50, 0), CustomLevelEdits.removeLevel(levels(81, 50, 10), "id1").startHundredths())
    }

    @Test
    fun renameLevel_targetOnly() {
        val original = levels(81, 50, 0)

        val renamed = CustomLevelEdits.renameLevel(original, "id2", "Good")
        assertEquals(listOf("L1", "Good", "L3"), renamed.map { it.name })
        assertEquals(original.map { it.startPercent }, renamed.map { it.startPercent })

        assertEquals(listOf("L1", "L2", " "), CustomLevelEdits.renameLevel(original, "id3", " ").map { it.name })
        assertEquals(original, CustomLevelEdits.renameLevel(original, "unknown", "X"))
    }

    @Test
    fun setLevelStart_storesRaw_andIgnoresLastOrUnknown() {
        val original = levels(81, 50, 23, 0)

        assertEquals(listOf(81, 120, 23, 0), CustomLevelEdits.setLevelStart(original, "id2", 1.2).startHundredths())
        assertEquals(1.2, CustomLevelEdits.setLevelStart(original, "id2", 1.2)[1].startPercent)
        assertEquals(listOf(81, 50, 40, 0), CustomLevelEdits.setLevelStart(original, "id3", 0.4).startHundredths())
        assertEquals(listOf(90, 50, 23, 0), CustomLevelEdits.setLevelStart(original, "id1", 0.9).startHundredths())
        assertSame(original, CustomLevelEdits.setLevelStart(original, "id4", 0.4))
        assertSame(original, CustomLevelEdits.setLevelStart(original, "unknown", 0.4))

        val afterDelete = CustomLevelEdits.removeLevel(original, "id4")
        assertEquals(listOf(81, 50, 0), CustomLevelEdits.setLevelStart(afterDelete, "id3", 0.4).startHundredths())
    }
}
