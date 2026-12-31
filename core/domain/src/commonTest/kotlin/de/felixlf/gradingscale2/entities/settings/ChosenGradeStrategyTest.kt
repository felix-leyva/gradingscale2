package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChosenGradeStrategyTest {
    private val whole = scale("1" to 0.92, "2" to 0.81, "3" to 0.0)
    private val fractions = scale("1" to 0.875, "2" to 0.625, "3" to 1.0 / 3, "4" to 0.0)
    private val narrow = scale("1" to 0.92, "2" to 0.91995, "3" to 0.5, "4" to 0.0)
    private val twins = scale("A" to 0.95, "B" to 0.9, "B2" to 0.9, "C" to 0.5, "D" to 0.0)
    private val lastTwins = scale("D" to 0.5, "E" to 0.2, "F" to 0.2)
    private val all = listOf(LowestPercentage, MiddlePercentage, HighestPercentage(0), HighestPercentage(1), HighestPercentage(2))

    @Test
    fun `the lowest percentage is the own threshold`() {
        assertPercentages(LowestPercentage, whole, "1" to 0.92, "2" to 0.81, "3" to 0.0)
        assertPercentages(LowestPercentage, fractions, "2" to 0.625, "3" to 1.0 / 3, "4" to 0.0)
        assertPercentages(LowestPercentage, narrow, "2" to 0.91995)
        assertPercentages(LowestPercentage, twins, "B" to 0.9, "B2" to 0.9)
        assertPercentages(LowestPercentage, lastTwins, "F" to 0.2)
    }

    @Test
    fun `the middle is the one of the rubric level`() {
        assertPercentages(MiddlePercentage, whole, "1" to 0.96, "2" to 0.86, "3" to 0.4)
        assertPercentages(MiddlePercentage, fractions, "2" to 0.75, "3" to 0.475, "4" to 0.16)
        assertPercentages(MiddlePercentage, twins, "B" to 0.92)
        assertPercentages(MiddlePercentage, lastTwins, "F" to 0.095)
        listOf(ShippedScaleFixtures.grundschule, ShippedScaleFixtures.nds, ShippedScaleFixtures.kmk).forEach { scale ->
            Levels.forGradeScale(scale).forEach { level ->
                assertEquals(level.midpoint, MiddlePercentage.percentageOrNull(scale, level.name), "${scale.id} ${level.name}")
            }
        }
    }

    @Test
    fun `the last grade reaches down to 0 so its middle can be below its threshold`() {
        val lastFromHalf = scale("1" to 0.6, "2" to 0.5)

        assertPercentages(LowestPercentage, lastFromHalf, "2" to 0.5)
        assertPercentages(MiddlePercentage, lastFromHalf, "2" to 0.295)
    }

    @Test
    fun `the middle is the exact one where the rubric level reaches the next grade`() {
        val halfPoint = scale("1" to 0.6299, "2" to 0.625, "3" to 0.0)
        assertEquals("1", halfPoint.nameByPercentageOrNull(Levels.forGradeScale(halfPoint)[1].midpoint))

        assertClose(0.62745, MiddlePercentage.percentageOrNull(halfPoint, "2"))
        assertClose(0.919975, MiddlePercentage.percentageOrNull(narrow, "2"))
    }

    @Test
    fun `the highest percentage has the decimals it is asked for`() {
        assertPercentages(HighestPercentage(0), whole, "1" to 1.0, "2" to 0.91, "3" to 0.8)
        assertPercentages(HighestPercentage(1), whole, "1" to 1.0, "2" to 0.919, "3" to 0.809)
        assertPercentages(HighestPercentage(2), whole, "1" to 1.0, "2" to 0.9199, "3" to 0.8099)
        assertPercentages(HighestPercentage(0), fractions, "2" to 0.87, "3" to 0.62, "4" to 0.33)
        assertPercentages(HighestPercentage(1), fractions, "2" to 0.874, "3" to 0.624, "4" to 0.333)
        assertPercentages(HighestPercentage(2), fractions, "2" to 0.8749, "3" to 0.6249, "4" to 0.3333)
        assertPercentages(HighestPercentage(2), twins, "B" to 0.9499)
        assertPercentages(HighestPercentage(2), lastTwins, "F" to 0.1999)
    }

    @Test
    fun `a grade narrower than a step gets more decimals`() {
        (0..2).forEach { decimals -> assertPercentages(HighestPercentage(decimals), narrow, "2" to 0.91999) }
        // The last step that is tried, and one that would be finer.
        val sixDecimals = scale("1" to 0.92, "2" to 0.919999985, "3" to 0.0)
        assertPercentages(HighestPercentage(2), sixDecimals, "2" to 0.91999999)
        val tooNarrow = scale("1" to 0.92, "2" to 0.919999995, "3" to 0.0)
        assertPercentages(HighestPercentage(2), tooNarrow, "2" to 0.919999995)
    }

    @Test
    fun `next to 0 nothing below 0 is given`() {
        assertPercentages(HighestPercentage(0), scale("1" to 0.5, "2" to 0.005), "2" to 0.49)
        assertPercentages(HighestPercentage(0), scale("1" to 0.5, "2" to 0.005, "3" to 0.0), "3" to 0.0)
        // No percentage is below the 0 of the better twin.
        assertPercentages(HighestPercentage(2), scale("1" to 0.5, "2" to 0.0, "3" to 0.0), "3" to 0.0)
    }

    /** No percentage gives back B2: whatever reaches 0.9 is read as B. */
    @Test
    fun `a grade behind its twin keeps the threshold`() {
        all.forEach { assertEquals(0.9, it.percentageOrNull(twins, "B2"), "$it") }
    }

    @Test
    fun `whatever the option the percentage gives back the grade`() {
        val halfPoint = scale("1" to 0.6299, "2" to 0.625, "3" to 0.0)
        val single = scale("only" to 0.4)
        val scales = listOf(whole, fractions, narrow, halfPoint, single, ShippedScaleFixtures.nds, ShippedScaleFixtures.kmk)
        val wrong = scales.flatMap { scale ->
            scale.sortedGrades.flatMap { grade ->
                all.mapNotNull { strategy ->
                    val given = strategy.percentageOrNull(scale, grade.namedGrade)
                    val read = given?.let { scale.nameByPercentageOrNull(it) }
                    "${grade.namedGrade}: $strategy gives $given, which is $read".takeIf { read != grade.namedGrade }
                }
            }
        }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun `the order of the stored grades does not matter`() {
        val shuffled = scale("3" to 0.0, "1" to 0.92, "2" to 0.81)

        assertPercentages(LowestPercentage, shuffled, "2" to 0.81)
        assertPercentages(MiddlePercentage, shuffled, "2" to 0.86)
        assertPercentages(HighestPercentage(2), shuffled, "2" to 0.9199)
    }

    @Test
    fun `of two grades with one name the better one counts`() {
        val sameName = scale("3" to 0.0, "2" to 0.6, "1" to 0.9, "2" to 0.8)

        assertPercentages(LowestPercentage, sameName, "2" to 0.8)
        assertPercentages(MiddlePercentage, sameName, "2" to 0.845)
        assertPercentages(HighestPercentage(2), sameName, "2" to 0.8999)
    }

    @Test
    fun `a single grade is also the best one`() {
        val single = scale("only" to 0.4)

        assertPercentages(LowestPercentage, single, "only" to 0.4)
        assertPercentages(MiddlePercentage, single, "only" to 0.5)
        assertPercentages(HighestPercentage(0), single, "only" to 1.0)
    }

    @Test
    fun `an unknown name and an empty scale give nothing`() {
        all.forEach { strategy ->
            assertNull(strategy.percentageOrNull(whole, "7"), "$strategy")
            assertNull(strategy.percentageOrNull(scale(), "1"), "$strategy")
        }
    }

    private fun assertPercentages(strategy: ChosenGradeStrategy, scale: GradeScale, vararg expected: Pair<String, Double>) =
        expected.forEach { (name, percentage) ->
            assertEquals(percentage, strategy.percentageOrNull(scale, name), "$strategy, grade $name")
        }

    private fun assertClose(expected: Double, actual: Double?) = assertEquals(expected, actual ?: Double.NaN, absoluteTolerance = 1e-12)

    private fun scale(vararg grades: Pair<String, Double>) = GradeScale(
        id = "s",
        gradeScaleName = "S",
        totalPoints = 10.0,
        grades = grades.mapIndexed { index, (name, percentage) -> Grade(name, percentage, "s", "S", "g$index") }.toPersistentList(),
    )
}
