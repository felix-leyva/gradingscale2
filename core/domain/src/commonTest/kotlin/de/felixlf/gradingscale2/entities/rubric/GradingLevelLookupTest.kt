package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradingLevelLookupTest {
    /** German 1–6 (board ranges), grades listed worst first so the lookup has to use the best-first order. */
    private val german = GradeScale(
        id = "de",
        gradeScaleName = "de",
        totalPoints = 100.0,
        grades = listOf("6" to 0.0, "4" to 0.5, "5" to 0.3, "3" to 0.67, "1" to 0.92, "2" to 0.81).map { (name, start) ->
            Grade(namedGrade = name, percentage = start, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-$name")
        }.toPersistentList(),
    )
    private val germanLevels = Levels.forGradeScale(german)
    private val nds = ShippedScaleFixtures.nds

    /** Levels.preset(FOUR) on the German scale: L1 0.81, L2 0.5, L3 0.3, L4 0.0. */
    private val customLevels = Levels.forCustomLevels(
        persistentListOf(
            CustomLevel("L1", "Excellent", 0.81),
            CustomLevel("L2", "Good", 0.5),
            CustomLevel("L3", "Satisfactory", 0.3),
            CustomLevel("L4", "Needs work", 0.0),
        ),
    )

    private fun germanName(percentage: Double) = GradingLevelLookup.levelFor(percentage, germanLevels, german)?.name

    private fun customKey(percentage: Double) = GradingLevelLookup.levelFor(percentage, customLevels, german)?.key

    @Test
    fun levelFor_onePerGrade_usesTheScaleLookup() {
        assertEquals("1", germanName(1.0))
        assertEquals("1", germanName(0.92))
        assertEquals("2", germanName(0.9198999999999999))
        assertEquals("2", germanName(0.81))
        assertEquals("3", germanName(0.80999))
        assertEquals("3", germanName(0.725))
        assertEquals("6", germanName(0.0))
    }

    @Test
    fun levelFor_onePerGrade_appliesTheCalculatorEpsilon() {
        // 0.25 × 0.27 + 0.75 × 0.99: 81 % in real arithmetic, graded 2 by the calculator.
        assertEquals("2", germanName(0.8099999999999999))
    }

    @Test
    fun levelFor_fractionalThreshold_followsTheScaleNotTheRoundedLevelStart() {
        val ndsLevels = Levels.forGradeScale(nds)
        // Level 3 starts at the rounded 0.63, but the scale (and the calculator) grade 0.627 as 3.
        assertEquals("3", GradingLevelLookup.levelFor(0.627, ndsLevels, nds)?.name)
        assertEquals("4", GradingLevelLookup.levelFor(0.624, ndsLevels, nds)?.name)
    }

    @Test
    fun levelFor_customLevels_firstReachedStart() {
        assertEquals("L2", customKey(0.805))
        assertEquals("L1", customKey(0.81))
        assertEquals("L1", customKey(0.8099999999999999))
        assertEquals("L2", customKey(0.80999))
        assertEquals("L2", customKey(0.5))
        assertEquals("L3", customKey(0.4999))
        assertEquals("L4", customKey(0.0))
        assertEquals("L1", customKey(1.0))
    }

    @Test
    fun levelFor_unvalidatedCustomLevels_belowEveryStart_isTheLastLevel() {
        val levels = Levels.forCustomLevels(persistentListOf(CustomLevel("A", "A", 0.6), CustomLevel("B", "B", 0.2)))
        assertEquals("B", GradingLevelLookup.levelFor(0.1, levels, german)?.key)
        assertEquals("A", GradingLevelLookup.levelFor(0.6, levels, german)?.key)
    }

    @Test
    fun levelFor_gradeLevelsOfAnotherScale_fallBackToTheLastLevel() {
        // Defensive: the scale's grade has no level (levels resolved from another scale).
        assertEquals("6", GradingLevelLookup.levelFor(0.95, germanLevels, nds)?.name)
    }

    @Test
    fun levelFor_emptyLevels_isNull() {
        assertNull(GradingLevelLookup.levelFor(0.5, emptyList<RubricLevel>().toImmutableList(), german))
    }

    @Test
    fun levelFor_scaleWithoutGrades_fallsBackToTheLastLevel() {
        // gradeByPercentageOrNull is null only for an empty scale (below the lowest grade it gives the lowest grade).
        val empty = german.copy(grades = persistentListOf())
        assertEquals("6", GradingLevelLookup.levelFor(0.5, germanLevels, empty)?.name)
    }

    @Test
    fun levelFor_customLevelStartingAtTheTop_isReachedByAFullScore() {
        // gradedPercentage(1.0) is capped at 1.0, so the start is reached exactly.
        val top = Levels.forCustomLevels(persistentListOf(CustomLevel("T", "Top", 1.0), CustomLevel("R", "Rest", 0.0)))
        assertEquals("T", GradingLevelLookup.levelFor(1.0, top, german)?.key)
        assertEquals("R", GradingLevelLookup.levelFor(0.99, top, german)?.key)
    }

    @Test
    fun levelOf_takesTheStoredLevel_andLooksUpTheExactValueOnlyWhenThatLevelIsGone() {
        fun levelOf(key: String, exact: Double?) =
            GradingLevelLookup.levelOf(CriterionGrade("e", "s", "c", key, exact), customLevels, german)?.key

        assertEquals("L3", levelOf("L3", exact = null))
        assertEquals("L3", levelOf("L3", exact = 0.9))
        assertEquals("L2", levelOf("gone", exact = 0.6))
        assertNull(levelOf("gone", exact = null))
    }
}
