package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

class ResultRoundingTest {
    /** Stored in no order. */
    private val whole = scale("4" to 0.5, "1" to 0.92, "6" to 0.0, "2" to 0.81, "3" to 0.67, "5" to 0.3)
    private val third = scale("a" to 1.0 / 3, "b" to 0.0)
    private val crowdedPercent = scale("a" to 0.92, "b" to 0.91995, "c" to 0.5, "d" to 0.0)
    private val crowdedPoints = scale("a" to 0.70349, "b" to 0.70341, "c" to 0.0)
    private val sep = scale("a" to 0.6, "b" to 0.1)
    private val ihk = scale("a" to 0.5, "b" to 0.06, "c" to 0.05)

    @Test
    fun `a percentage is rounded half up`() {
        assertPercent(17.0 / 30, whole, "57", "56.7", "56.67")
        assertPercent(20.0 / 30, scale("a" to 0.5, "b" to 0.0), "67", "66.7", "66.67")
        assertPercent(1.0, whole, "100", "100", "100")
        assertPercent(0.0, whole, "0", "0", "0")
        assertPercent(0.0004, whole, "0", "0", "0.04")
        assertPercent(0.9996, whole, "100", "100", "99.96")
    }

    @Test
    fun `a percentage that would read as the next grade is cut`() {
        // 20 of 30 is below the 67 % of grade 3, so whole numbers cannot say "67".
        assertPercent(20.0 / 30, whole, "66", "66.7", "66.67")
        assertPercent(0.806, whole, "80", "80.6", "80.6")
        assertPercent(0.80999, whole, "80", "80.9", "80.99")
        assertPercent(0.9199, whole, "91", "91.9", "91.99")
    }

    @Test
    fun `a percentage within the tolerance reads as the threshold it reached`() {
        assertPercent(0.8099999999999999, whole, "81", "81", "81")
        assertPercent(0.81 - 2e-9, whole, "80", "80.9", "80.99")
    }

    @Test
    fun `where rounding and cutting mislead the number is raised`() {
        assertPercent(1.0 / 3, third, "34", "33.4", "33.34")
        assertPoints(10.0 / 3, 10.0, third, "4", "3.4", "3.34")
        assertPoints(7.035, 10.5, whole, "8", "7.1", "7.04")
    }

    @Test
    fun `only where all three mislead there are more decimals`() {
        assertPercent(0.91997, crowdedPercent, "91.997", "91.997", "91.997")
        assertPoints(7.0342, 10.0, crowdedPoints, "7.0342", "7.0342", "7.0342")
        // Narrower than the last decimal that is tried: nothing fits, and the number is rounded there.
        val tooNarrow = scale("a" to 0.9200000024, "b" to 0.9200000013, "c" to 0.0)
        assertPercent(0.9200000013, tooNarrow, "92", "92", "92")
    }

    @Test
    fun `the noise of a product does not round down`() {
        assertPoints(1.9049999999999998, 2.0, whole, "2", "1.9", "1.91")
        assertPercent(0.565, whole, "57", "56.5", "56.5")
    }

    @Test
    fun `an entered percentage with two decimals reads as it was entered`() {
        assertPercent(0.9198999999999999, whole, "91", "91.9", "91.99")
        assertPercent(0.7212000000000001, whole, "72", "72.1", "72.12")
        assertPercent(0.29, whole, "29", "29", "29")
        assertPercent(0.9199999999999999, whole, "92", "92", "92")
    }

    @Test
    fun `points are rounded unless that reads as another grade`() {
        assertPoints(0.81 * 27, 27.0, whole, "22", "21.9", "21.87")
        assertPoints(80.999, 100.0, whole, "80", "80.9", "80.99")
        assertPoints(8.1, 10.0, whole, "9", "8.1", "8.1")
        assertPoints(25_000_000.75, 50_000_000.0, whole, "25000001", "25000000.8", "25000000.75")
        assertPoints(12_345_678_901.255, 20_000_000_000.0, whole, "12345678901", "12345678901.3", "12345678901.26")
    }

    @Test
    fun `points just below a threshold are cut`() {
        assertPoints(8.0999, 10.0, whole, "8", "8", "8.09")
        assertPoints(80.999, 100.0, whole, "80", "80.9", "80.99")
        assertPoints(80.499999, 100.0, whole, "80", "80.5", "80.5")
        assertPoints(8.1, 10.0, whole, "9", "8.1", "8.1")
    }

    @Test
    fun `all points read exactly like the total`() {
        assertPoints(27.5, 27.5, whole, "27.5", "27.5", "27.5")
        assertPoints(10.555, 10.555, whole, "10.56", "10.56", "10.56")
        assertPoints(27.5 * (1 - 1e-10), 27.5, whole, "27.5", "27.5", "27.5")
        // The noise of a sum above the total.
        assertPoints(27.500000000000004, 27.5, whole, "27.5", "27.5", "27.5")
        assertPoints(27.5, 27.5, gradeScale = null, "27.5", "27.5", "27.5")
    }

    @Test
    fun `points just below the total are no more than the total`() {
        // "3" is more than there are, and "2" is another grade.
        assertPoints(2.45, 2.5, whole, "2.5", "2.5", "2.45")
        assertPoints(27.499, 27.5, whole, "27", "27.5", "27.5")
    }

    @Test
    fun `points above the total keep their number`() {
        assertPoints(12.0, 10.0, whole, "12", "12", "12")
    }

    @Test
    fun `nothing is clamped`() {
        assertPercent(1.2, whole, "120", "120", "120")
        assertPercent(-0.05, whole, "-5", "-5", "-5")
    }

    @Test
    fun `of two grades with one threshold the better one is read`() {
        val twins = scale("c" to 0.0, "b2" to 0.8, "a" to 0.9, "b" to 0.8)

        assertPercent(0.8, twins, "80", "80", "80")
        assertPercent(0.89996, twins, "89", "89.9", "89.99")
        assertPercent(0.79996, twins, "79", "79.9", "79.99")
    }

    @Test
    fun `without a grade a number is only rounded`() {
        listOf(null, scale()).forEach { none ->
            assertPercent(0.806, none, "81", "80.6", "80.6")
            assertPercent(0.80999, none, "81", "81", "81")
            assertPoints(80.996, 100.0, none, "81", "81", "81")
            assertNeeded(13.4, 134.0, none, "14", "13.4", "13.4")
        }
    }

    @Test
    fun `what is no number reads 0`() {
        listOf(whole, null).forEach { scale ->
            listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach {
                assertPercent(it, scale, "0", "0", "0")
                assertPoints(it, 10.0, scale, "0", "0", "0")
                assertNeeded(it, 10.0, scale, "0", "0", "0")
            }
            assertPoints(0.0, 0.0, scale, "0", "0", "0")
            assertNeeded(0.0, 0.0, scale, "0", "0", "0")
        }
    }

    @Test
    fun `needed points are never less than the minimum`() {
        assertPoints(13.4, 134.0, sep, "13", "13.4", "13.4")
        assertNeeded(13.4, 134.0, sep, "14", "13.4", "13.4")
        assertNeeded(0.05 * 27, 27.0, ihk, "1.4", "1.4", "1.35")
        assertNeeded(0.67 * 27, 27.0, whole, "19", "18.1", "18.09")
        assertNeeded(0.0, 27.0, whole, "0", "0", "0")
        assertNeeded(27.5, 27.5, scale("a" to 1.0, "b" to 0.0), "27.5", "27.5", "27.5")
    }

    @Test
    fun `needed points for which nothing fits are raised`() {
        // Between two thresholds that are closer than the last decimal.
        val tooNarrow = scale("a" to 0.70000003, "b" to 0.70000002, "c" to 0.0)
        assertPoints(7.0000002, 10.0, tooNarrow, "7", "7", "7")
        assertNeeded(7.0000002, 10.0, tooNarrow, "7.000001", "7.000001", "7.000001")
    }

    private fun assertPercent(percentage: Double, gradeScale: GradeScale?, vararg expected: String) =
        assertEquals(expected.toList(), ALL.map { it.percentText(percentage, gradeScale) }, "$percentage")

    private fun assertPoints(points: Double, total: Double, gradeScale: GradeScale?, vararg expected: String) =
        assertEquals(expected.toList(), ALL.map { it.pointsText(points, total, gradeScale) }, "$points of $total")

    private fun assertNeeded(points: Double, total: Double, gradeScale: GradeScale?, vararg expected: String) =
        assertEquals(expected.toList(), ALL.map { it.neededPointsText(points, total, gradeScale) }, "needed: $points of $total")

    private fun scale(vararg grades: Pair<String, Double>) = GradeScale(
        id = "s",
        gradeScaleName = "S",
        totalPoints = 10.0,
        grades = grades.mapIndexed { index, (name, percentage) -> Grade(name, percentage, "s", "S", "g$index") }.toPersistentList(),
    )

    private companion object {
        val ALL = ShownDecimals.entries.map { CalculationStrategies.resultRounding(CalculationSettings(decimals = it)) }
    }
}
