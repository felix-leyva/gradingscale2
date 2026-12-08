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

    @Test
    fun forGradeScaleProducesExactSpecRangesAndMidpointsForGermanScale() {
        val levels = Levels.forGradeScale(germanScale())

        assertEquals(listOf("1", "2", "3", "4", "5", "6"), levels.map { it.name })
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), levels.map { it.grade?.namedGrade })
        assertEquals(listOf(92, 81, 67, 50, 30, 0), levels.map { it.startPercent })
        assertEquals(listOf(100, 91, 80, 66, 49, 29), levels.map { it.endPercent })
        val expectedMidpoints = listOf(0.96, 0.86, 0.735, 0.58, 0.395, 0.145)
        levels.forEachIndexed { idx, level ->
            assertTrue(abs(expectedMidpoints[idx] - level.midpoint) < 1e-9)
            assertTrue(abs(expectedMidpoints[idx] * 100.0 - level.midpointPercent) < 1e-9)
        }
    }

    @Test
    fun forGradeScaleHandlesPoints0To15AndNonZeroBottomThreshold() {
        val ptsLevels = Levels.forGradeScale(points0To15Scale())
        assertEquals(16, ptsLevels.size)
        assertEquals(95..100, ptsLevels.first().startPercent..ptsLevels.first().endPercent)
        assertEquals(0..19, ptsLevels.last().startPercent..ptsLevels.last().endPercent)
        assertTrue(abs(0.975 - ptsLevels.first().midpoint) < 1e-9)
        assertTrue(abs(0.295 - ptsLevels.first { it.name == "2" }.midpoint) < 1e-9)
        assertTrue(abs(0.095 - ptsLevels.last().midpoint) < 1e-9)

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
        assertEquals(listOf(90, 80, 70, 60, 0), usaLevels.map { it.startPercent })
        assertEquals(listOf(100, 89, 79, 69, 59), usaLevels.map { it.endPercent })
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
        assertEquals(listOf(88, 75, 63, 50, 25, 0), ndsLevels.map { it.startPercent })
        assertEquals(listOf(100, 87, 74, 62, 49, 24), ndsLevels.map { it.endPercent })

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
        assertEquals(listOf(95, 95, 0), tightLevels.map { it.startPercent })
        assertEquals(listOf(100, 95, 94), tightLevels.map { it.endPercent })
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
        assertEquals(0, singleLevels[0].startPercent)
        assertEquals(100, singleLevels[0].endPercent)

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
        assertEquals(100..100, top100Levels[0].startPercent..top100Levels[0].endPercent)
        assertEquals(0..99, top100Levels[1].startPercent..top100Levels[1].endPercent)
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
            CustomLevel(id = "L1", name = "Excellent", startPercent = 85),
            CustomLevel(id = "L2", name = "Good", startPercent = 60),
            CustomLevel(id = "L3", name = "Not yet", startPercent = 0),
        )
        val levels = Levels.forCustomLevels(custom)
        assertEquals(listOf("L1", "L2", "L3"), levels.map { it.key })
        assertEquals(listOf(85, 60, 0), levels.map { it.startPercent })
        assertEquals(listOf(100, 84, 59), levels.map { it.endPercent })
        assertTrue(levels.all { it.grade == null })

        // Unvalidated > 100 and Int.MIN_VALUE predecessor starts clamp cleanly without overlap or overflow
        val over100Levels = Levels.forCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 120),
                CustomLevel("L2", "Mid", 60),
                CustomLevel("L3", "Low", 0),
            ),
        )
        assertEquals(listOf(100..100, 60..99, 0..59), over100Levels.map { it.startPercent..it.endPercent })

        val minIntLevels = Levels.forCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Bad", Int.MIN_VALUE),
                CustomLevel("L2", "Low", 0),
            ),
        )
        assertEquals(listOf(0..100, 0..0), minIntLevels.map { it.startPercent..it.endPercent })

        val rubric = Rubric(
            id = "r1",
            name = "Test",
            gradeScaleId = "de",
            levelMode = LevelMode.Custom(custom),
            criteria = persistentListOf(Criterion(id = "c1", name = "All", weight = 100)),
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
            persistentListOf(CustomLevel(id = "L1", name = "Only", startPercent = 0)),
            scale,
        )
        assertFalse(singleAtZero.hasMinimumLevels)
        assertFalse(singleAtZero.isValid)
        assertNull(singleAtZero.items[0].error)

        val singleNonZero = Levels.validateCustomLevels(
            persistentListOf(CustomLevel(id = "L1", name = "Only", startPercent = 50)),
            scale,
        )
        assertFalse(singleNonZero.isValid)
        assertEquals(CustomLevelError.LastLevelMustStartAtZero(50), singleNonZero.items[0].error)

        // Valid boundary: [100, 0] and [1, 0]
        assertTrue(
            Levels.validateCustomLevels(
                persistentListOf(
                    CustomLevel("L1", "Top", 100),
                    CustomLevel("L2", "Rest", 0),
                ),
                scale,
            ).isValid,
        )
        assertTrue(
            Levels.validateCustomLevels(
                persistentListOf(
                    CustomLevel("L1", "Pass", 1),
                    CustomLevel("L2", "Zero", 0),
                ),
                scale,
            ).isValid,
        )

        // Exceeds 100
        val over100 = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 101),
                CustomLevel("L2", "Low", 0),
            ),
            scale,
        )
        assertTrue(over100.hasMinimumLevels)
        assertFalse(over100.isValid)
        assertEquals(CustomLevelError.ExceedsMaximum(100), over100.items[0].error)

        // Neighbor > 100 or invalid last != 0 does not trigger impossible MustStartAboveBelow on row above
        val invalidMiddle120 = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 80),
                CustomLevel("L2", "Mid", 120),
                CustomLevel("L3", "Low", 0),
            ),
            scale,
        )
        assertFalse(invalidMiddle120.isValid)
        assertNull(invalidMiddle120.items[0].error)
        assertEquals(CustomLevelError.ExceedsMaximum(100), invalidMiddle120.items[1].error)
        assertTrue(invalidMiddle120.items[1].fullyCoveredGrades.isEmpty())
        assertEquals(99, invalidMiddle120.items[2].endPercent)

        val invalidMiddle100 = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 80),
                CustomLevel("L2", "Mid", 100),
                CustomLevel("L3", "Low", 0),
            ),
            scale,
        )
        assertNull(invalidMiddle100.items[0].error)
        assertEquals(CustomLevelError.MustStartBelowAbove(80), invalidMiddle100.items[1].error)

        val invalidLastWithValidFirst = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 50),
                CustomLevel("L2", "Last", 60),
            ),
            scale,
        )
        assertNull(invalidLastWithValidFirst.items[0].error)
        assertEquals(CustomLevelError.LastLevelMustStartAtZero(60), invalidLastWithValidFirst.items[1].error)

        // Row below > 100 clamps endPercent to 99 instead of 119
        val rowBelowOver100 = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 120),
                CustomLevel("L2", "Mid", 50),
                CustomLevel("L3", "Low", 0),
            ),
            scale,
        )
        assertTrue(rowBelowOver100.items[0].fullyCoveredGrades.isEmpty())
        assertEquals(99, rowBelowOver100.items[1].endPercent)

        // Must start below above (>= above) and above below (<= below)
        val notBelowAbove = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 80),
                CustomLevel("L2", "Mid", 80),
                CustomLevel("L3", "Low", 0),
            ),
            scale,
        )
        assertFalse(notBelowAbove.isValid)
        assertEquals(CustomLevelError.MustStartAboveBelow(80), notBelowAbove.items[0].error)
        assertEquals(CustomLevelError.MustStartBelowAbove(80), notBelowAbove.items[1].error)
        assertTrue(notBelowAbove.items[1].fullyCoveredGrades.isEmpty())
        assertTrue(notBelowAbove.items[1].splitGrades.isEmpty())

        // Must start above below (<= below, including negative start)
        val notAboveBelow = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 80),
                CustomLevel("L2", "Mid", 40),
                CustomLevel("L3", "Low", 50),
                CustomLevel("L4", "Last", 0),
            ),
            scale,
        )
        assertFalse(notAboveBelow.isValid)
        assertNull(notAboveBelow.items[0].error)
        assertEquals(CustomLevelError.MustStartAboveBelow(50), notAboveBelow.items[1].error)
        assertEquals(CustomLevelError.MustStartBelowAbove(40), notAboveBelow.items[2].error)
        assertNull(notAboveBelow.items[3].error)

        val negativeStart = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", -5),
                CustomLevel("L2", "Last", 0),
            ),
            scale,
        )
        assertFalse(negativeStart.isValid)
        assertEquals(CustomLevelError.MustStartAboveBelow(0), negativeStart.items[0].error)
        assertTrue(negativeStart.items[0].fullyCoveredGrades.isEmpty())
        assertTrue(negativeStart.items[0].splitGrades.isEmpty())

        // Last level not 0
        val lastNotZero = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 80),
                CustomLevel("L2", "Last", 10),
            ),
            scale,
        )
        assertFalse(lastNotZero.isValid)
        assertEquals(CustomLevelError.LastLevelMustStartAtZero(10), lastNotZero.items[1].error)
    }

    @Test
    fun validateCustomLevelsDetectsSplitGradesAndFullCoverage() {
        val de = germanScale()
        // 80..100 splits grade 3 (67..80); 50..79 also splits grade 3 (67..80)
        val splitResult = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "High", 80),
                CustomLevel("L2", "Mid", 50),
                CustomLevel("L3", "Low", 0),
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
                CustomLevel("L1", "Top", 76),
                CustomLevel("L2", "Inner", 70),
                CustomLevel("L3", "Low", 0),
            ),
            de,
        )
        assertTrue(innerBand.items[1].fullyCoveredGrades.isEmpty())
        assertEquals(listOf("3"), innerBand.items[1].splitGrades.map { it.name })

        // Clean alignment on Points 0-15: 80..100, 60..79, 40..59, 0..39 -> 0 splits
        val cleanResult = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Excellent", 80),
                CustomLevel("L2", "Good", 60),
                CustomLevel("L3", "Basic", 40),
                CustomLevel("L4", "Not yet", 0),
            ),
            points0To15Scale(),
        )
        assertTrue(cleanResult.isValid)
        assertFalse(cleanResult.hasSplitGrades)

        // Single-percent band (lo == hi): [92, 91, 0] -> band 91..91 is inside grade 2 (81..91)
        val singlePercentBand = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Top", 92),
                CustomLevel("L2", "Boundary", 91),
                CustomLevel("L3", "Rest", 0),
            ),
            de,
        )
        assertTrue(singlePercentBand.isValid)
        assertEquals(1, singlePercentBand.items[1].index)
        assertEquals(91, singlePercentBand.items[1].startPercent)
        assertEquals(91, singlePercentBand.items[1].endPercent)
        assertEquals(listOf("2"), singlePercentBand.items[1].splitGrades.map { it.name })
        assertTrue(singlePercentBand.items[1].fullyCoveredGrades.isEmpty())

        // Exact boundary touching: [68, 50, 0] -> L2 is 50..67, grade 3 starts at 67 -> splits grade 3
        val exactEndTouch = Levels.validateCustomLevels(
            persistentListOf(
                CustomLevel("L1", "High", 68),
                CustomLevel("L2", "Mid", 50),
                CustomLevel("L3", "Low", 0),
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
        assertEquals(listOf(80, 60, 40, 0), pts4.map { it.startPercent })
        val pts4Validation = Levels.validateCustomLevels(pts4, pts)
        assertTrue(pts4Validation.isValid)
        assertFalse(pts4Validation.hasSplitGrades)

        // Points 0-15 with 3 and 5 presets
        val pts3 = Levels.preset(pts, LevelPreset.THREE) { it.name }
        assertEquals(3, pts3.size)
        assertEquals(listOf("L1-3", "L2-3", "L3-3"), pts3.map { it.id })
        assertEquals(LevelPreset.THREE.labels.map { it.name }, pts3.map { it.name })
        assertTrue(Levels.validateCustomLevels(pts3, pts).let { it.isValid && !it.hasSplitGrades })

        val pts5 = Levels.preset(pts, LevelPreset.FIVE) { it.name }
        assertEquals(5, pts5.size)
        assertEquals(listOf("L1-5", "L2-5", "L3-5", "L4-5", "L5-5"), pts5.map { it.id })
        assertEquals(LevelPreset.FIVE.labels.map { it.name }, pts5.map { it.name })
        assertTrue(Levels.validateCustomLevels(pts5, pts).let { it.isValid && !it.hasSplitGrades })

        // German 1-6: 6 grades -> 4 groups (2, 2, 1, 1): [81, 50, 30, 0]
        val de4 = Levels.preset(de, LevelPreset.FOUR) { it.name }
        assertEquals(listOf(81, 50, 30, 0), de4.map { it.startPercent })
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
        assertEquals(0, capped.last().startPercent)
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
        assertEquals(listOf(95, 0), tightPreset.map { it.startPercent })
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
        assertEquals(listOf(80, 0), nearZeroPreset.map { it.startPercent })
        assertTrue(Levels.validateCustomLevels(nearZeroPreset, nearZeroScale).isValid)

        // Empty scale returns empty preset
        val emptyScale = GradeScale(id = "e", gradeScaleName = "E", totalPoints = 10.0, grades = persistentListOf())
        assertTrue(Levels.preset(emptyScale, LevelPreset.FOUR) { it.name }.isEmpty())
    }
}
