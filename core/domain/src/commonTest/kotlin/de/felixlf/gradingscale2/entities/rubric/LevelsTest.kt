package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LevelsTest {

    private fun germanScale(): GradeScale = GradeScale(
        id = "de",
        gradeScaleName = "German grades 1–6",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade(namedGrade = "1", percentage = 0.92, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-1"),
            Grade(namedGrade = "2", percentage = 0.81, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-2"),
            Grade(namedGrade = "3", percentage = 0.67, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-3"),
            Grade(namedGrade = "4", percentage = 0.50, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-4"),
            Grade(namedGrade = "5", percentage = 0.30, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-5"),
            Grade(namedGrade = "6", percentage = 0.00, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-6"),
        ),
    )

    private fun points0To15Scale(): GradeScale {
        val thresholds = listOf(
            15 to 0.95, 14 to 0.90, 13 to 0.85, 12 to 0.80,
            11 to 0.75, 10 to 0.70, 9 to 0.65, 8 to 0.60,
            7 to 0.55, 6 to 0.50, 5 to 0.45, 4 to 0.40,
            3 to 0.33, 2 to 0.27, 1 to 0.20, 0 to 0.00,
        )
        return GradeScale(
            id = "pts",
            gradeScaleName = "Points 0–15",
            totalPoints = 15.0,
            grades = thresholds.map { (pts, pct) ->
                Grade(
                    namedGrade = pts.toString(),
                    percentage = pct,
                    idOfGradeScale = "pts",
                    nameOfScale = "pts",
                    uuid = "pts-$pts",
                )
            }.toPersistentList(),
        )
    }

    private fun scaleWithCount(count: Int): GradeScale = GradeScale(
        id = "s-$count",
        gradeScaleName = "Scale $count",
        totalPoints = 100.0,
        grades = (0 until count).map { i ->
            val pct = if (i == count - 1) 0.0 else (count - i).toDouble() / (count + 1)
            Grade(
                namedGrade = "G${i + 1}",
                percentage = pct,
                idOfGradeScale = "s-$count",
                nameOfScale = "Scale $count",
                uuid = "g-$i",
            )
        }.toPersistentList(),
    )

    private fun hundredths(vararg values: Int): List<Double> = values.map { it / 100.0 }

    private fun RubricLevel.bounds(): List<Double> = listOf(startPercent, endPercent)

    private fun CustomLevelValidationItem.bounds(): List<Double> = listOf(startPercent, endPercent)

    private fun assertClose(expected: List<Double>, actual: List<Double>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (want, got) -> assertTrue(abs(want - got) < 1e-9, "expected $want but was $got") }
    }

    private fun levels(vararg starts: Double) =
        starts.mapIndexed { index, start -> CustomLevel("L${index + 1}", "Level ${index + 1}", start) }.toPersistentList()

    private fun errors(vararg starts: Double): List<CustomLevelError?> =
        Levels.validateCustomLevels(levels(*starts), germanScale()).items.map { it.error }

    private fun twoGradeScale35(): GradeScale = GradeScale(
        id = "s35",
        gradeScaleName = "Pass at 35",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade(namedGrade = "Pass", percentage = 0.35, idOfGradeScale = "s35", nameOfScale = "s35", uuid = "pass"),
            Grade(namedGrade = "Fail", percentage = 0.0, idOfGradeScale = "s35", nameOfScale = "s35", uuid = "fail"),
        ),
    )

    @Test
    fun forGradeScaleProducesExactSpecRangesAndMidpointsForGermanScale() {
        val levels = Levels.forGradeScale(germanScale())

        assertEquals(listOf("1", "2", "3", "4", "5", "6"), levels.map { it.name })
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), levels.map { it.grade?.namedGrade })
        assertEquals(hundredths(92, 81, 67, 50, 30, 0), levels.map { it.startPercent })
        assertEquals(listOf(0.92, 0.81, 0.67, 0.5, 0.3, 0.0), levels.map { it.startPercent })
        assertEquals(hundredths(100, 91, 80, 66, 49, 29), levels.map { it.endPercent })
        // Bit-identical to the former integer-percent `(start + end) / 200.0` midpoints.
        assertEquals(listOf(0.96, 0.86, 0.735, 0.58, 0.395, 0.145), levels.map { it.midpoint })
        assertEquals(listOf(192 / 200.0, 172 / 200.0, 147 / 200.0, 116 / 200.0, 79 / 200.0, 29 / 200.0), levels.map { it.midpoint })
    }

    @Test
    fun forGradeScaleHandlesPoints0To15AndNonZeroBottomThreshold() {
        val ptsLevels = Levels.forGradeScale(points0To15Scale())
        assertEquals(16, ptsLevels.size)
        assertEquals(hundredths(95, 100), ptsLevels.first().bounds())
        assertEquals(hundredths(0, 19), ptsLevels.last().bounds())
        assertEquals(0.975, ptsLevels.first().midpoint)
        assertEquals(0.295, ptsLevels.first { it.name == "2" }.midpoint)
        assertEquals(0.095, ptsLevels.last().midpoint)

        // Non-zero bottom threshold (e.g. USA 50% or Grundschule 1%) still starts lowest level at 0
        val usaScale = GradeScale(
            id = "usa",
            gradeScaleName = "USA",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade(namedGrade = "A", percentage = 0.90, idOfGradeScale = "usa", nameOfScale = "usa", uuid = "a"),
                Grade(namedGrade = "B", percentage = 0.80, idOfGradeScale = "usa", nameOfScale = "usa", uuid = "b"),
                Grade(namedGrade = "C", percentage = 0.70, idOfGradeScale = "usa", nameOfScale = "usa", uuid = "c"),
                Grade(namedGrade = "D", percentage = 0.60, idOfGradeScale = "usa", nameOfScale = "usa", uuid = "d"),
                Grade(namedGrade = "F", percentage = 0.50, idOfGradeScale = "usa", nameOfScale = "usa", uuid = "f"),
            ),
        )
        val usaLevels = Levels.forGradeScale(usaScale)
        assertEquals(hundredths(90, 80, 70, 60, 0), usaLevels.map { it.startPercent })
        assertEquals(hundredths(100, 89, 79, 69, 59), usaLevels.map { it.endPercent })
        assertEquals(listOf(0.95, 0.845, 0.745, 0.645, 0.295), usaLevels.map { it.midpoint })
    }

    @Test
    fun forGradeScaleHandlesContinuousFractionalAndCloseThresholds() {
        val niedersachsen = GradeScale(
            id = "nds",
            gradeScaleName = "Niedersachsen",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade(namedGrade = "1", percentage = 0.875, idOfGradeScale = "nds", nameOfScale = "nds", uuid = "n1"),
                Grade(namedGrade = "2", percentage = 0.75, idOfGradeScale = "nds", nameOfScale = "nds", uuid = "n2"),
                Grade(namedGrade = "3", percentage = 0.625, idOfGradeScale = "nds", nameOfScale = "nds", uuid = "n3"),
                Grade(namedGrade = "4", percentage = 0.50, idOfGradeScale = "nds", nameOfScale = "nds", uuid = "n4"),
                Grade(namedGrade = "5", percentage = 0.25, idOfGradeScale = "nds", nameOfScale = "nds", uuid = "n5"),
                Grade(namedGrade = "6", percentage = 0.00, idOfGradeScale = "nds", nameOfScale = "nds", uuid = "n6"),
            ),
        )
        val ndsLevels = Levels.forGradeScale(niedersachsen)
        assertEquals(hundredths(88, 75, 63, 50, 25, 0), ndsLevels.map { it.startPercent })
        assertEquals(hundredths(100, 87, 74, 62, 49, 24), ndsLevels.map { it.endPercent })
        assertEquals(listOf(0.94, 0.81, 0.685, 0.56, 0.37, 0.12), ndsLevels.map { it.midpoint })

        // Tightly spaced thresholds that round to the same integer percent still keep start <= end
        val tightScale = GradeScale(
            id = "tight",
            gradeScaleName = "Tight",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade(namedGrade = "A+", percentage = 0.954, idOfGradeScale = "tight", nameOfScale = "tight", uuid = "t1"),
                Grade(namedGrade = "A", percentage = 0.951, idOfGradeScale = "tight", nameOfScale = "tight", uuid = "t2"),
                Grade(namedGrade = "F", percentage = 0.0, idOfGradeScale = "tight", nameOfScale = "tight", uuid = "t3"),
            ),
        )
        val tightLevels = Levels.forGradeScale(tightScale)
        assertEquals(hundredths(95, 95, 0), tightLevels.map { it.startPercent })
        assertEquals(hundredths(100, 95, 94), tightLevels.map { it.endPercent })
        // The quantized 0.95 midpoint of "A" is clamped up to its exact 0.951 threshold.
        assertEquals(listOf(0.975, 0.951, 0.47), tightLevels.map { it.midpoint })
        assertTrue(tightLevels.all { it.startPercent <= it.endPercent })
    }

    @Test
    fun forGradeScaleHandlesEmptyAndSingleGradeAndTopAt100() {
        val emptyScale = GradeScale(
            id = "empty",
            gradeScaleName = "Empty",
            totalPoints = 100.0,
            grades = persistentListOf(),
        )
        assertTrue(Levels.forGradeScale(emptyScale).isEmpty())

        val singleScale = GradeScale(
            id = "single",
            gradeScaleName = "Single",
            totalPoints = 10.0,
            grades = persistentListOf(
                Grade(namedGrade = "Pass", percentage = 0.5, idOfGradeScale = "single", nameOfScale = "single", uuid = "p"),
            ),
        )
        val singleLevels = Levels.forGradeScale(singleScale)
        assertEquals(1, singleLevels.size)
        assertEquals(0.0, singleLevels[0].startPercent)
        assertEquals(1.0, singleLevels[0].endPercent)

        val top100 = GradeScale(
            id = "top100",
            gradeScaleName = "Top100",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade(namedGrade = "Max", percentage = 1.0, idOfGradeScale = "top100", nameOfScale = "top100", uuid = "m1"),
                Grade(namedGrade = "Rest", percentage = 0.0, idOfGradeScale = "top100", nameOfScale = "top100", uuid = "m2"),
            ),
        )
        val top100Levels = Levels.forGradeScale(top100)
        assertEquals(hundredths(100, 100), top100Levels[0].bounds())
        assertEquals(hundredths(0, 99), top100Levels[1].bounds())
    }

    @Test
    fun defaultModeIsCustomUsesSevenGradeThreshold() {
        assertFalse(Levels.defaultModeIsCustom(scaleWithCount(6)))
        assertFalse(Levels.defaultModeIsCustom(scaleWithCount(7)))
        assertTrue(Levels.defaultModeIsCustom(scaleWithCount(8)))
        assertTrue(Levels.defaultModeIsCustom(points0To15Scale()))
    }

    @Test
    fun forCustomLevelsAndForRubricResolveExpectedRanges() {
        assertTrue(Levels.forCustomLevels(persistentListOf()).isEmpty())

        val custom = persistentListOf(
            CustomLevel(id = "L1", name = "Excellent", startPercent = 0.85),
            CustomLevel(id = "L2", name = "Good", startPercent = 0.6),
            CustomLevel(id = "L3", name = "Not yet", startPercent = 0.0),
        )
        val levels = Levels.forCustomLevels(custom)
        assertEquals(listOf("L1", "L2", "L3"), levels.map { it.key })
        assertEquals(listOf(0.85, 0.6, 0.0), levels.map { it.startPercent })
        assertEquals(listOf(1.0, 0.85 - 0.01, 0.6 - 0.01), levels.map { it.endPercent })
        assertClose(listOf(1.0, 0.84, 0.59), levels.map { it.endPercent })
        assertTrue(levels.all { it.grade == null })

        // Unvalidated > 1.0 and hugely negative predecessor starts clamp cleanly without overlap
        val over100Levels = Levels.forCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 1.2),
                CustomLevel("L2", "Mid", 0.6),
                CustomLevel("L3", "Low", 0.0),
            ),
        )
        assertEquals(
            listOf(listOf(1.0, 1.0), listOf(0.6, 1.0 - 0.01), listOf(0.0, 0.6 - 0.01)),
            over100Levels.map { it.bounds() },
        )

        val minIntLevels = Levels.forCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Bad", -Double.MAX_VALUE),
                CustomLevel("L2", "Low", 0.0),
            ),
        )
        assertEquals(listOf(listOf(0.0, 1.0), listOf(0.0, 0.0)), minIntLevels.map { it.bounds() })

        val rubric = Rubric(
            id = "r1",
            name = "Test",
            gradeScaleId = "de",
            levelMode = LevelMode.Custom(custom),
            criteria = persistentListOf(Criterion(id = "c1", name = "All", weight = 1.0)),
        )
        assertEquals(levels, Levels.forRubric(rubric, germanScale()))

        val onePerGradeRubric = rubric.copy(levelMode = LevelMode.OnePerGrade)
        assertEquals(Levels.forGradeScale(germanScale()), Levels.forRubric(onePerGradeRubric, germanScale()))
    }

    @Test
    fun validateCustomLevelsChecksMinimumCountAndOrderingRules() {
        val scale = germanScale()

        // Fewer than 2 levels
        val emptyValidation = Levels.validateCustomLevels(persistentListOf(), scale)
        assertFalse(emptyValidation.hasMinimumLevels)
        assertFalse(emptyValidation.isValid)

        val singleAtZero = Levels.validateCustomLevels(
            persistentListOf(CustomLevel(id = "L1", name = "Only", startPercent = 0.0)),
            scale,
        )
        assertFalse(singleAtZero.hasMinimumLevels)
        assertFalse(singleAtZero.isValid)
        assertNull(singleAtZero.items[0].error)

        val singleNonZero = Levels.validateCustomLevels(
            persistentListOf(CustomLevel(id = "L1", name = "Only", startPercent = 0.5)),
            scale,
        )
        assertFalse(singleNonZero.isValid)
        assertEquals(CustomLevelError.LastLevelMustStartAtZero(0.5), singleNonZero.items[0].error)

        // Valid boundary: [1.0, 0.0] and [0.01, 0.0]
        assertTrue(
            Levels.validateCustomLevels(
                persistentListOf(
                    CustomLevel("L1", "Top", 1.0),
                    CustomLevel("L2", "Rest", 0.0),
                ),
                scale,
            ).isValid,
        )
        assertTrue(
            Levels.validateCustomLevels(
                persistentListOf(
                    CustomLevel("L1", "Pass", 0.01),
                    CustomLevel("L2", "Zero", 0.0),
                ),
                scale,
            ).isValid,
        )

        // Exceeds 1.0
        val over100 = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 1.01),
                CustomLevel("L2", "Low", 0.0),
            ),
            scale,
        )
        assertTrue(over100.hasMinimumLevels)
        assertFalse(over100.isValid)
        assertEquals(CustomLevelError.ExceedsMaximum(1.0), over100.items[0].error)

        // Neighbor > 1.0 or invalid last != 0 does not trigger impossible MustStartAboveBelow on row above
        val invalidMiddle120 = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 0.8),
                CustomLevel("L2", "Mid", 1.2),
                CustomLevel("L3", "Low", 0.0),
            ),
            scale,
        )
        assertFalse(invalidMiddle120.isValid)
        assertNull(invalidMiddle120.items[0].error)
        assertEquals(CustomLevelError.ExceedsMaximum(1.0), invalidMiddle120.items[1].error)
        assertTrue(invalidMiddle120.items[1].fullyCoveredGrades.isEmpty())
        assertEquals(1.2, invalidMiddle120.items[1].startPercent)
        assertEquals(1.0, invalidMiddle120.items[1].endPercent)
        assertEquals(1.0 - 0.01, invalidMiddle120.items[2].endPercent)

        val invalidMiddle100 = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 0.8),
                CustomLevel("L2", "Mid", 1.0),
                CustomLevel("L3", "Low", 0.0),
            ),
            scale,
        )
        assertNull(invalidMiddle100.items[0].error)
        assertEquals(CustomLevelError.MustStartBelowAbove(0.8), invalidMiddle100.items[1].error)

        val invalidLastWithValidFirst = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 0.5),
                CustomLevel("L2", "Last", 0.6),
            ),
            scale,
        )
        assertNull(invalidLastWithValidFirst.items[0].error)
        assertEquals(CustomLevelError.LastLevelMustStartAtZero(0.6), invalidLastWithValidFirst.items[1].error)

        // Row above > 1.0 clamps endPercent to 0.99 instead of 1.19
        val rowBelowOver100 = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 1.2),
                CustomLevel("L2", "Mid", 0.5),
                CustomLevel("L3", "Low", 0.0),
            ),
            scale,
        )
        assertTrue(rowBelowOver100.items[0].fullyCoveredGrades.isEmpty())
        assertEquals(1.0 - 0.01, rowBelowOver100.items[1].endPercent)

        // Must start below above (>= above - step) and above below (<= below + step)
        val notBelowAbove = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 0.8),
                CustomLevel("L2", "Mid", 0.8),
                CustomLevel("L3", "Low", 0.0),
            ),
            scale,
        )
        assertFalse(notBelowAbove.isValid)
        assertEquals(CustomLevelError.MustStartAboveBelow(0.8), notBelowAbove.items[0].error)
        assertEquals(CustomLevelError.MustStartBelowAbove(0.8), notBelowAbove.items[1].error)
        assertTrue(notBelowAbove.items[1].fullyCoveredGrades.isEmpty())
        assertTrue(notBelowAbove.items[1].splitGrades.isEmpty())

        // Must start above below (<= below, including negative start)
        val notAboveBelow = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 0.8),
                CustomLevel("L2", "Mid", 0.4),
                CustomLevel("L3", "Low", 0.5),
                CustomLevel("L4", "Last", 0.0),
            ),
            scale,
        )
        assertFalse(notAboveBelow.isValid)
        assertNull(notAboveBelow.items[0].error)
        assertEquals(CustomLevelError.MustStartAboveBelow(0.5), notAboveBelow.items[1].error)
        assertEquals(CustomLevelError.MustStartBelowAbove(0.4), notAboveBelow.items[2].error)
        assertNull(notAboveBelow.items[3].error)

        val negativeStart = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", -0.05),
                CustomLevel("L2", "Last", 0.0),
            ),
            scale,
        )
        assertFalse(negativeStart.isValid)
        assertEquals(CustomLevelError.MustStartAboveBelow(0.0), negativeStart.items[0].error)
        // The item reports the raw start; only range/coverage use the clamped value.
        assertEquals(-0.05, negativeStart.items[0].startPercent)
        assertEquals(1.0, negativeStart.items[0].endPercent)
        assertTrue(negativeStart.items[0].fullyCoveredGrades.isEmpty())
        assertTrue(negativeStart.items[0].splitGrades.isEmpty())

        // Last level not 0
        val lastNotZero = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 0.8),
                CustomLevel("L2", "Last", 0.1),
            ),
            scale,
        )
        assertFalse(lastNotZero.isValid)
        assertEquals(CustomLevelError.LastLevelMustStartAtZero(0.1), lastNotZero.items[1].error)
    }

    @Test
    fun customLevelsThirdsAreValidAndResolveSpecRanges() {
        val thirds = levels(2.0 / 3.0, 1.0 / 3.0, 0.0)
        val validation = Levels.validateCustomLevels(thirds, germanScale())
        assertTrue(validation.isValid)

        val resolved = Levels.forCustomLevels(thirds)
        assertEquals(
            listOf(listOf(2.0 / 3.0, 1.0), listOf(1.0 / 3.0, 2.0 / 3.0 - 0.01), listOf(0.0, 1.0 / 3.0 - 0.01)),
            resolved.map { it.bounds() },
        )
        // Spec §6 inclusive rule (Q2-A): midpoints sit below the "pure" thirds 5/6, 1/2, 1/6.
        assertClose(listOf(0.8333333333333334, 0.495, 0.16166666666666668), resolved.map { it.midpoint })
        assertEquals(resolved.map { it.bounds() }, validation.items.map { it.bounds() })

        val unsorted = Levels.validateCustomLevels(levels(1.0 / 3.0, 2.0 / 3.0, 0.0), germanScale())
        assertFalse(unsorted.isValid)
        assertEquals(CustomLevelError.MustStartBelowAbove(1.0 / 3.0), unsorted.items[1].error)
    }

    @Test
    fun customLevelsValidationAppliesEpsilonToEveryRule() {
        // Last level must start at 0 (within EPSILON), including -0.0.
        assertEquals(listOf(null, null), errors(0.5, 0.0))
        assertEquals(listOf(null, null), errors(0.5, -0.0))
        assertEquals(listOf(null, null), errors(0.5, 5e-10))
        assertEquals(CustomLevelError.LastLevelMustStartAtZero(2e-9), errors(0.5, 2e-9)[1])
        assertEquals(CustomLevelError.LastLevelMustStartAtZero(-2e-9), errors(0.5, -2e-9)[1])

        // Maximum 1.0 (within EPSILON).
        assertEquals(listOf(null, null), errors(1.0 + 5e-10, 0.0))
        assertEquals(CustomLevelError.ExceedsMaximum(1.0), errors(1.0 + 2e-9, 0.0)[0])

        // At least one LEVEL_STEP below the level above.
        assertEquals(listOf(null, null, null), errors(0.5, 0.49 + 5e-10, 0.0))
        assertEquals(CustomLevelError.MustStartBelowAbove(0.5), errors(0.5, 0.49 + 2e-9, 0.0)[1])

        // At least one LEVEL_STEP above the level below.
        assertEquals(listOf(null, null, null, null), errors(0.8, 0.3 - 5e-10, 0.29, 0.0))
        assertEquals(
            listOf(null, CustomLevelError.MustStartAboveBelow(0.29), CustomLevelError.MustStartBelowAbove(0.3 - 2e-9), null),
            errors(0.8, 0.3 - 2e-9, 0.29, 0.0),
        )

        // A gap of exactly one LEVEL_STEP is valid; half a step is not.
        assertEquals(listOf(null, null, null), errors(0.5, 0.49, 0.0))
        assertEquals(listOf(null, null, null, null), errors(0.8, 0.29, 0.28, 0.0))
        assertEquals(
            listOf(null, CustomLevelError.MustStartAboveBelow(0.29), CustomLevelError.MustStartBelowAbove(0.295), null),
            errors(0.8, 0.295, 0.29, 0.0),
        )

        // Negative non-last start and near-duplicates.
        assertEquals(CustomLevelError.MustStartAboveBelow(0.0), errors(0.5, -0.1, 0.0)[1])
        assertEquals(CustomLevelError.MustStartBelowAbove(0.5), errors(0.5, 0.5 - 1e-12, 0.0)[1])

        // Non-finite starts are programmer errors rejected at construction.
        assertFailsWith<IllegalArgumentException> { CustomLevel("L1", "NaN", Double.NaN) }
        assertFailsWith<IllegalArgumentException> { CustomLevel("L1", "Inf", Double.POSITIVE_INFINITY) }
        assertFailsWith<IllegalArgumentException> { CustomLevel("L1", "-Inf", Double.NEGATIVE_INFINITY) }
    }

    @Test
    fun customLevelsRangeTrapsKeepCoverageCorrect() {
        // (a) 0.35 - 0.01 is one ulp below 0.34. The helper never raises an end, so it stays 0.33999999999999997 and
        // the EPSILON in the coverage check keeps the lowest grade [0.0, 0.34] fully covered instead of split.
        val scale35 = twoGradeScale35()
        assertEquals(hundredths(0, 34), Levels.forGradeScale(scale35).last().bounds())
        val trapA = Levels.validateCustomLevels(levels(0.35, 0.0), scale35)
        assertTrue(trapA.isValid)
        assertEquals(0.35 - 0.01, trapA.items[1].endPercent)
        assertEquals(0.33999999999999997, trapA.items[1].endPercent)
        assertEquals(listOf("Fail"), trapA.items[1].fullyCoveredGrades.map { it.name })
        assertTrue(trapA.items[1].splitGrades.isEmpty())
        assertEquals(listOf("Pass"), trapA.items[0].fullyCoveredGrades.map { it.name })
        assertTrue(trapA.items[0].splitGrades.isEmpty())
        assertFalse(trapA.hasSplitGrades)

        // (b) 0.29 - 0.01 = 0.27999999999999997 < 0.28: the end is coerced up to the start, so coverage is computed.
        val trapBLevels = levels(0.8, 0.29, 0.28, 0.0)
        val trapB = Levels.validateCustomLevels(trapBLevels, germanScale())
        assertTrue(trapB.isValid)
        assertEquals(0.28, trapB.items[2].startPercent)
        assertEquals(0.28, trapB.items[2].endPercent)
        assertTrue(trapB.items[2].fullyCoveredGrades.isEmpty())
        assertEquals(listOf("6"), trapB.items[2].splitGrades.map { it.name })
        assertEquals(Levels.forCustomLevels(trapBLevels).map { it.bounds() }, trapB.items.map { it.bounds() })

        // (c) A misaligned boundary splits grade 2 from both sides; grade 1 (listed first) is not split.
        val misaligned = Levels.validateCustomLevels(levels(0.85, 0.0), germanScale())
        assertTrue(misaligned.isValid)
        assertEquals(listOf("1"), misaligned.items[0].fullyCoveredGrades.map { it.name })
        assertEquals(listOf("2"), misaligned.items[0].splitGrades.map { it.name })
        assertEquals(listOf("3", "4", "5", "6"), misaligned.items[1].fullyCoveredGrades.map { it.name })
        assertEquals(listOf("2"), misaligned.items[1].splitGrades.map { it.name })
    }

    @Test
    fun customLevelsExactEpsilonThresholdsAreInclusive() {
        // Values sitting exactly on each EPSILON-adjusted threshold (same arithmetic as production) are accepted.
        assertEquals(listOf(null, null), errors(0.5, 1e-9))
        assertEquals(listOf(null, null), errors(1.0 + 1e-9, 0.0))
        assertEquals(listOf(null, null, null), errors(0.5, 0.5 - 0.01 + 1e-9, 0.0))
        assertNull(errors(0.8, 0.29 + 0.01 - 1e-9, 0.29, 0.0)[1])

        val de = germanScale()
        // Custom start exactly EPSILON above grade 3's start (0.67) still fully covers it.
        val startOnEdge = Levels.validateCustomLevels(levels(0.81, 0.67 + 1e-9, 0.0), de)
        assertEquals(listOf("3"), startOnEdge.items[1].fullyCoveredGrades.map { it.name })
        assertTrue(startOnEdge.items[1].splitGrades.isEmpty())

        // Custom end exactly EPSILON below grade 3's end (0.80) still fully covers it.
        val endOnEdge = Levels.validateCustomLevels(levels(0.8 + 0.01 - 1e-9, 0.5, 0.0), de)
        assertEquals(listOf("3", "4"), endOnEdge.items[1].fullyCoveredGrades.map { it.name })
        assertTrue(endOnEdge.items[1].splitGrades.isEmpty())

        // Touching within EPSILON counts as overlap: grade 4 ends at 0.66 and grade 2 starts at 0.81.
        val touchesBelow = Levels.validateCustomLevels(levels(0.66 + 1e-9, 0.0), de)
        assertEquals(listOf("4"), touchesBelow.items[0].splitGrades.map { it.name })
        val touchesAbove = Levels.validateCustomLevels(levels(0.81 + 0.01 - 1e-9, 0.5, 0.0), de)
        assertEquals(listOf("2"), touchesAbove.items[1].splitGrades.map { it.name })
    }

    @Test
    fun customLevelEndCoercesIntoStartAndRejectsUnclampedStart() {
        assertEquals(1.0, Levels.customLevelEnd(0.0, null))
        assertEquals(1.0, Levels.customLevelEnd(1.0, 1.0))
        assertEquals(0.28, Levels.customLevelEnd(0.28, 0.29))
        assertEquals(0.5 - 0.01, Levels.customLevelEnd(0.0, 0.5))
        assertFailsWith<IllegalArgumentException> { Levels.customLevelEnd(1.0 + 1e-6, null) }
        assertFailsWith<IllegalArgumentException> { Levels.customLevelEnd(-1e-6, 0.5) }
    }

    @Test
    fun validateCustomLevelsDetectsSplitGradesAndFullCoverage() {
        val de = germanScale()
        // 80..100 splits grade 3 (67..80); 50..79 also splits grade 3 (67..80)
        val splitResult = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "High", 0.8),
                CustomLevel("L2", "Mid", 0.5),
                CustomLevel("L3", "Low", 0.0),
            ),
            de,
        )
        assertTrue(splitResult.isValid)
        assertTrue(splitResult.hasSplitGrades)
        assertEquals(listOf("1", "2"), splitResult.items[0].fullyCoveredGrades.map { it.name })
        assertEquals(listOf("3"), splitResult.items[0].splitGrades.map { it.name })
        assertEquals(listOf("4"), splitResult.items[1].fullyCoveredGrades.map { it.name })
        assertEquals(listOf("3"), splitResult.items[1].splitGrades.map { it.name })
        assertEquals(listOf("5", "6"), splitResult.items[2].fullyCoveredGrades.map { it.name })
        assertTrue(splitResult.items[2].splitGrades.isEmpty())

        // Band strictly inside grade 3 (e.g. 70..75): no fully covered grades, splits grade 3
        val innerBand = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 0.76),
                CustomLevel("L2", "Inner", 0.7),
                CustomLevel("L3", "Low", 0.0),
            ),
            de,
        )
        assertTrue(innerBand.items[1].fullyCoveredGrades.isEmpty())
        assertEquals(listOf("3"), innerBand.items[1].splitGrades.map { it.name })

        // Clean alignment on Points 0-15: 80..100, 60..79, 40..59, 0..39 -> 0 splits
        val cleanResult = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Excellent", 0.8),
                CustomLevel("L2", "Good", 0.6),
                CustomLevel("L3", "Basic", 0.4),
                CustomLevel("L4", "Not yet", 0.0),
            ),
            points0To15Scale(),
        )
        assertTrue(cleanResult.isValid)
        assertFalse(cleanResult.hasSplitGrades)

        // Single-percent band (lo == hi): [92, 91, 0] -> band 91..91 is inside grade 2 (81..91)
        val singlePercentBand = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 0.92),
                CustomLevel("L2", "Boundary", 0.91),
                CustomLevel("L3", "Rest", 0.0),
            ),
            de,
        )
        assertTrue(singlePercentBand.isValid)
        assertEquals(1, singlePercentBand.items[1].index)
        assertEquals(0.91, singlePercentBand.items[1].startPercent)
        assertEquals(0.91, singlePercentBand.items[1].endPercent)
        assertEquals(listOf("2"), singlePercentBand.items[1].splitGrades.map { it.name })
        assertTrue(singlePercentBand.items[1].fullyCoveredGrades.isEmpty())

        // Exact boundary touching: [68, 50, 0] -> L2 is 50..67, grade 3 starts at 67 -> splits grade 3
        val exactEndTouch = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "High", 0.68),
                CustomLevel("L2", "Mid", 0.5),
                CustomLevel("L3", "Low", 0.0),
            ),
            de,
        )
        assertTrue(exactEndTouch.isValid)
        assertEquals(listOf("3"), exactEndTouch.items[1].splitGrades.map { it.name })
        assertEquals(listOf("4"), exactEndTouch.items[1].fullyCoveredGrades.map { it.name })
    }

    @Test
    fun presetsProduceValidNonSplittingLevelsForGermanAndPointsScales() {
        val de = germanScale()
        val pts = points0To15Scale()

        // Points 0-15: 16 grades -> 4 groups of 4: [80, 60, 40, 0]
        val pts4 = Levels.preset(pts, LevelPreset.FOUR) { it.name }
        assertEquals(4, pts4.size)
        assertEquals(listOf("L1", "L2", "L3", "L4"), pts4.map { it.id })
        assertEquals(LevelPreset.FOUR.labels.map { it.name }, pts4.map { it.name })
        assertEquals(listOf(0.8, 0.6, 0.4, 0.0), pts4.map { it.startPercent })
        val pts4Validation = Levels.validateCustomLevels(pts4, pts)
        assertTrue(pts4Validation.isValid)
        assertFalse(pts4Validation.hasSplitGrades)

        // Points 0-15 with 3 and 5 presets
        val pts3 = Levels.preset(pts, LevelPreset.THREE) { it.name }
        assertEquals(3, pts3.size)
        assertEquals(listOf("L1-3", "L2-3", "L3-3"), pts3.map { it.id })
        assertEquals(LevelPreset.THREE.labels.map { it.name }, pts3.map { it.name })
        assertEquals(hundredths(70, 45, 0), pts3.map { it.startPercent })
        assertTrue(Levels.validateCustomLevels(pts3, pts).let { it.isValid && !it.hasSplitGrades })

        val pts5 = Levels.preset(pts, LevelPreset.FIVE) { it.name }
        assertEquals(5, pts5.size)
        assertEquals(listOf("L1-5", "L2-5", "L3-5", "L4-5", "L5-5"), pts5.map { it.id })
        assertEquals(LevelPreset.FIVE.labels.map { it.name }, pts5.map { it.name })
        assertEquals(hundredths(80, 65, 50, 33, 0), pts5.map { it.startPercent })
        assertTrue(Levels.validateCustomLevels(pts5, pts).let { it.isValid && !it.hasSplitGrades })

        // German 1-6: 6 grades -> 4 groups (2, 2, 1, 1): [81, 50, 30, 0]
        val de4 = Levels.preset(de, LevelPreset.FOUR) { it.name }
        assertEquals(hundredths(81, 50, 30, 0), de4.map { it.startPercent })
        assertEquals(listOf("L1", "L2", "L3", "L4"), de4.map { it.id })
        assertTrue(Levels.validateCustomLevels(de4, de).let { it.isValid && !it.hasSplitGrades })

        // German 1-6 with 3 and 5 presets
        assertTrue(
            Levels.validateCustomLevels(
                Levels.preset(de, LevelPreset.THREE) { it.name },
                de,
            ).let { it.isValid && !it.hasSplitGrades },
        )
        assertTrue(
            Levels.validateCustomLevels(
                Levels.preset(de, LevelPreset.FIVE) { it.name },
                de,
            ).let { it.isValid && !it.hasSplitGrades },
        )

        // Scale smaller than preset count caps at scale size and preserves NOT_YET at 0%
        val threeGradeScale = scaleWithCount(3)
        val capped = Levels.preset(threeGradeScale, LevelPreset.FIVE) { it.name }
        assertEquals(3, capped.size)
        assertEquals(0.0, capped.last().startPercent)
        assertEquals(LevelPresetLabel.NOT_YET.name, capped.last().name)
        assertTrue(Levels.validateCustomLevels(capped, threeGradeScale).isValid)

        val twoGradeScale = scaleWithCount(2)
        val twoLevelPreset = Levels.preset(twoGradeScale, LevelPreset.FOUR) { it.name }
        assertEquals(listOf(LevelPresetLabel.EXCELLENT.name, LevelPresetLabel.NOT_YET.name), twoLevelPreset.map { it.name })
        assertTrue(Levels.validateCustomLevels(twoLevelPreset, twoGradeScale).isValid)

        // Colliding fractional thresholds & non-last grade rounding to 0 still yield valid presets
        val tightScale = GradeScale(
            id = "tight",
            gradeScaleName = "Tight",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade("A+", 0.954, "tight", "Tight", "t1"),
                Grade("A", 0.951, "tight", "Tight", "t2"),
                Grade("F", 0.0, "tight", "Tight", "t3"),
            ),
        )
        val tightPreset = Levels.preset(tightScale, LevelPreset.FOUR) { it.name }
        assertEquals(hundredths(95, 0), tightPreset.map { it.startPercent })
        assertTrue(Levels.validateCustomLevels(tightPreset, tightScale).isValid)

        val nearZeroScale = GradeScale(
            id = "nz",
            gradeScaleName = "NearZero",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade("1", 0.80, "nz", "NearZero", "n1"),
                Grade("2", 0.004, "nz", "NearZero", "n2"),
                Grade("3", 0.0, "nz", "NearZero", "n3"),
            ),
        )
        val nearZeroPreset = Levels.preset(nearZeroScale, LevelPreset.THREE) { it.name }
        assertEquals(hundredths(80, 0), nearZeroPreset.map { it.startPercent })
        assertTrue(Levels.validateCustomLevels(nearZeroPreset, nearZeroScale).isValid)

        // Empty scale returns empty preset
        val emptyScale = GradeScale(id = "e", gradeScaleName = "E", totalPoints = 10.0, grades = persistentListOf())
        assertTrue(Levels.preset(emptyScale, LevelPreset.FOUR) { it.name }.isEmpty())
    }

    /** Same ids only for the same number of levels, whichever preset they come from. */
    @Test
    fun preset_idsNameTheRealNumberOfLevels() {
        fun ids(gradeCount: Int, preset: LevelPreset) =
            Levels.preset(ShippedScaleFixtures.scaleWithGrades(gradeCount), preset) { it.name }.map { it.id }

        LevelPreset.entries.forEach { preset ->
            assertEquals(listOf("L1-1"), ids(1, preset))
            assertEquals(listOf("L1-2", "L2-2"), ids(2, preset))
            assertEquals(listOf("L1-3", "L2-3", "L3-3"), ids(3, preset))
        }
        assertEquals(listOf("L1-3", "L2-3", "L3-3"), ids(4, LevelPreset.THREE))
        listOf(LevelPreset.FOUR, LevelPreset.FIVE).forEach { assertEquals(listOf("L1", "L2", "L3", "L4"), ids(4, it)) }
        assertEquals(listOf("L1", "L2", "L3", "L4"), ids(5, LevelPreset.FOUR))
        assertEquals(listOf("L1-5", "L2-5", "L3-5", "L4-5", "L5-5"), ids(5, LevelPreset.FIVE))
    }

    /** Thresholds that become equal when rounded, unsorted, and a lowest one that is not 0. */
    private val narrowScale = ShippedScaleFixtures.scaleWithGrades(4).let { scale ->
        val percentages = listOf(0.951, 0.01, 0.954, 0.29)
        scale.copy(grades = scale.grades.mapIndexed { index, grade -> grade.copy(percentage = percentages[index]) }.toPersistentList())
    }

    @Test
    fun copyOf_keepsTheExactThresholdsBestFirst() {
        val nds = ShippedScaleFixtures.nds
        assertEquals(listOf(0.875, 0.75, 0.625, 0.5, 0.25, 0.0), Levels.copyOf(nds).map { it.startPercent })
        assertEquals(
            listOf("s4-G3" to 0.954, "s4-G1" to 0.951, "s4-G4" to 0.29, "s4-G2" to 0.01),
            Levels.copyOf(narrowScale).map { it.id to it.startPercent },
        )
        assertEquals(listOf("G3", "G1", "G4", "G2"), Levels.copyOf(narrowScale).map { it.name })
    }

    /** What a version before #328 stored has to mean the same as a new copy, or texts would move to other levels. */
    @Test
    fun fromCopy_readsAnOldAndANewCopyAlike() {
        listOf(ShippedScaleFixtures.nds, ShippedScaleFixtures.kmk, narrowScale).forEach { scale ->
            val oldCopy = Levels.forGradeScale(scale).map { CustomLevel(it.key, it.name, it.startPercent) }.toPersistentList()

            assertEquals(Levels.forCustomLevels(oldCopy), Levels.fromCopy(oldCopy))
            assertEquals(Levels.fromCopy(oldCopy), Levels.fromCopy(Levels.copyOf(scale)))
        }
        assertTrue(Levels.fromCopy(persistentListOf()).isEmpty())
    }

    /** The copy of a deleted scale stands for it: same keys, names and ranges, but no grades. */
    @Test
    fun fromCopy_givesTheSameLevelsAsTheScale() {
        listOf(ShippedScaleFixtures.grundschule, ShippedScaleFixtures.nds, ShippedScaleFixtures.kmk, narrowScale).forEach { scale ->
            val original = Levels.forGradeScale(scale)
            val copy = Levels.fromCopy(Levels.copyOf(scale))

            assertEquals(original.map { it.key }, copy.map { it.key })
            assertEquals(original.map { it.name }, copy.map { it.name })
            assertEquals(original.map { it.startPercent }, copy.map { it.startPercent })
        }
        assertTrue(Levels.copyOf(ShippedScaleFixtures.grundschule.copy(grades = persistentListOf())).isEmpty())
    }
}
