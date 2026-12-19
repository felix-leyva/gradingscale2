package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.rubric.CustomLevelError
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.grundschule
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.kmk
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.kmkNames
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.levels
import kotlinx.collections.immutable.PersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomLevelRowsBuilderTest {

    private fun rows(levels: PersistentList<CustomLevel>, scale: GradeScale) =
        CustomLevelRowsBuilder.build(levels, Levels.validateCustomLevels(levels, scale))

    @Test
    fun customRows_kmkPreset_rangesCoverageAndPositions() {
        val rows = rows(levels(80, 60, 40, 0), kmk)

        assertEquals(listOf("e", "g", "b", "n"), rows.map { it.id })
        assertEquals(listOf(1, 2, 3, 4), rows.map { it.number })
        assertEquals(listOf(0, 1, 2, 3), rows.map { it.rampIndex })
        assertEquals(listOf("Excellent", "Good", "Basic", "Not yet"), rows.map { it.name })
        assertEquals(listOf(80, 60, 40, 0), rows.map { it.startInput })
        assertEquals(listOf(false, false, false, true), rows.map { it.isLast })
        assertEquals(listOf(80, 60, 40, 0), rows.map { it.rangeStart })
        assertEquals(listOf(100, 79, 59, 39), rows.map { it.rangeEnd })
        assertEquals(kmkNames.chunked(4), rows.map { it.fullyCoveredGradeNames })
        assertTrue(rows.none { it.hasError || it.splitsGrade })
    }

    @Test
    fun customRows_splitGrades_onlyOnSplittingRows() {
        val rows = rows(levels(70, 50, 23, 0), grundschule)

        assertEquals(listOf(true, true, false, false), rows.map { it.splitsGrade })
        assertEquals(listOf("3"), rows[0].splitGrades.map { it.name })
        assertEquals(67, rows[0].splitGrades.single().startPercent)
        assertEquals(80, rows[0].splitGrades.single().endPercent)
        assertEquals("3", rows[0].splitGrades.single().badge)
        assertEquals(listOf("1", "2"), rows[0].fullyCoveredGradeNames)
        assertEquals(listOf("3"), rows[1].splitGrades.map { it.name })
        assertEquals(listOf("4"), rows[1].fullyCoveredGradeNames)
        assertEquals(listOf("5"), rows[2].fullyCoveredGradeNames)
        assertEquals(listOf("6"), rows[3].fullyCoveredGradeNames)
    }

    @Test
    fun customRows_errorsReplaceCoverage() {
        val rows = rows(levels(81, 85, 30, 0), grundschule)

        assertEquals(CustomLevelError.MustStartAboveBelow(0.85), rows[0].error)
        assertEquals(CustomLevelError.MustStartBelowAbove(0.81), rows[1].error)
        assertTrue(rows[0].hasError)
        assertEquals(emptyList(), rows[0].fullyCoveredGradeNames)
        assertEquals(emptyList(), rows[0].splitGrades)
        assertFalse(rows[0].splitsGrade)
        assertNull(rows[2].error)
        assertFalse(rows[2].hasError)
    }

    @Test
    fun customRows_rawInputAndRoundedEnds() {
        val above = rows(levels(80, 120, 40, 0), grundschule)
        assertEquals(120, above[1].startInput)
        assertEquals(100, above[1].rangeStart)
        assertEquals(CustomLevelError.ExceedsMaximum(), above[1].error)

        // 0.94 − 0.01 = 0.9299999999999999 must show 93, not 92.
        val ulp = rows(levels(94, 0), grundschule)
        assertEquals(93, ulp[1].rangeEnd)
        assertEquals(0, ulp[1].rangeStart)
    }
}
