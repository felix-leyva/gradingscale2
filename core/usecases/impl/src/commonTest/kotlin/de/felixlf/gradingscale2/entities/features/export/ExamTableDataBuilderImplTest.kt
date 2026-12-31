package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExamTableDataBuilderImplTest {

    private val builder = ExamTableDataBuilderImpl()
    private val rounding = CalculationStrategies.defaultRounding

    private val sampleGrades = persistentListOf(
        Grade(namedGrade = "1", percentage = 0.90, idOfGradeScale = "scale-1", nameOfScale = "Scale 1", uuid = "u1"),
        Grade(namedGrade = "2", percentage = 0.75, idOfGradeScale = "scale-1", nameOfScale = "Scale 1", uuid = "u2"),
        Grade(namedGrade = "3", percentage = 0.60, idOfGradeScale = "scale-1", nameOfScale = "Scale 1", uuid = "u3"),
        Grade(namedGrade = "4", percentage = 0.50, idOfGradeScale = "scale-1", nameOfScale = "Scale 1", uuid = "u4"),
        Grade(namedGrade = "5", percentage = 0.00, idOfGradeScale = "scale-1", nameOfScale = "Scale 1", uuid = "u5"),
    )

    private val sampleScale = GradeScale(
        id = "scale-1",
        gradeScaleName = "Sample Scale",
        totalPoints = 80.0,
        grades = sampleGrades,
    )

    @Test
    fun emptyGrades_returnsEmptyList() {
        val emptyScale = sampleScale.copy(grades = persistentListOf())
        val options = TableExportOptions(sortDescending = true)

        val result = builder.buildRows(emptyScale, options, totalPoints = 100.0, rounding = rounding)

        assertTrue(result.isEmpty())
    }

    @Test
    fun totalPointsZeroOrNegative_fallsBackToGradeScaleTotalPoints() {
        val options = TableExportOptions(sortDescending = true)

        // totalPoints = 0.0 should fall back to sampleScale.totalPoints (80.0)
        val resultZero = builder.buildRows(sampleScale, options, totalPoints = 0.0, rounding = rounding)
        assertEquals(5, resultZero.size)
        val topRowZero = resultZero.first()
        assertEquals("72", topRowZero.minPointsText) // 0.90 * 80.0
        assertEquals("80", topRowZero.maxPointsText) // 1.0 * 80.0

        // totalPoints negative should also fall back to sampleScale.totalPoints (80.0)
        val resultNegative = builder.buildRows(sampleScale, options, totalPoints = -10.0, rounding = rounding)
        assertEquals(5, resultNegative.size)
        val topRowNeg = resultNegative.first()
        assertEquals("72", topRowNeg.minPointsText)
        assertEquals("80", topRowNeg.maxPointsText)
    }

    @Test
    fun positiveTotalPoints_usesCustomTotalPoints() {
        val options = TableExportOptions(sortDescending = true)

        val result = builder.buildRows(sampleScale, options, totalPoints = 100.0, rounding = rounding)
        assertEquals(5, result.size)

        // Top grade (1): min% = 0.90, max% = maxOf(1.0, 0.90) = 1.0
        val row1 = result[0]
        assertEquals("1", row1.gradeName)
        assertEquals("90", row1.minPointsText)
        assertEquals("100", row1.maxPointsText)
        assertEquals(0.90, row1.minPercentage, 0.001)
        assertEquals(1.0, row1.maxPercentage, 0.001)

        // Second grade (2): min% = 0.75, max% = sortedGrades[0].percentage = 0.90
        val row2 = result[1]
        assertEquals("2", row2.gradeName)
        assertEquals("75", row2.minPointsText)
        assertEquals("90", row2.maxPointsText)
        assertEquals(0.75, row2.minPercentage, 0.001)
        assertEquals(0.90, row2.maxPercentage, 0.001)
    }

    @Test
    fun sortOrder_descendingVsAscending() {
        val descOptions = TableExportOptions(sortDescending = true)
        val ascOptions = TableExportOptions(sortDescending = false)

        val descResult = builder.buildRows(sampleScale, descOptions, totalPoints = 100.0, rounding = rounding)
        val ascResult = builder.buildRows(sampleScale, ascOptions, totalPoints = 100.0, rounding = rounding)

        assertEquals("1", descResult.first().gradeName)
        assertEquals("5", descResult.last().gradeName)

        assertEquals("5", ascResult.first().gradeName)
        assertEquals("1", ascResult.last().gradeName)

        assertEquals(descResult.reversed(), ascResult)
    }

    @Test
    fun nonFiniteTotalPoints_fallsBackToGradeScaleTotalPoints() {
        listOf(Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN).forEach { badTotal ->
            val rows = builder.buildRows(
                sampleScale,
                TableExportOptions(sortDescending = true),
                totalPoints = badTotal,
                rounding = rounding,
            )
            assertEquals(5, rows.size)
            assertEquals(listOf("72", "60", "48", "40", "0"), rows.map { it.minPointsText })
            assertEquals("72", rows.first().minPointsText)
            assertEquals("80", rows.first().maxPointsText)
        }
    }

    private fun scaleOf(vararg percentages: Double) = sampleScale.copy(
        grades = percentages.mapIndexed { index, percentage ->
            Grade(
                namedGrade = "${index + 1}",
                percentage = percentage,
                idOfGradeScale = "scale-1",
                nameOfScale = "Scale 1",
                uuid = "u$index",
            )
        }.toPersistentList(),
    )

    private fun rangesOf(scale: GradeScale, totalPoints: Double, decimals: ShownDecimals): List<String> = builder
        .buildRows(scale, TableExportOptions(), totalPoints, CalculationStrategies.resultRounding(CalculationSettings(decimals = decimals)))
        .map { "${it.minPointsText} – ${it.maxPointsText}" }

    @Test
    fun ranges_followTheOption_andTouch() {
        val scale = scaleOf(0.92, 0.81, 0.67, 0.5, 0.3, 0.0)

        assertEquals(
            listOf("25 – 27", "22 – 25", "19 – 22", "14 – 19", "9 – 14", "0 – 9"),
            rangesOf(scale, 27.0, ShownDecimals.Whole),
        )
        assertEquals(
            listOf("24.9 – 27", "21.9 – 24.9", "18.1 – 21.9", "13.5 – 18.1", "8.1 – 13.5", "0 – 8.1"),
            rangesOf(scale, 27.0, ShownDecimals.One),
        )
        assertEquals("21.87 – 24.84", rangesOf(scale, 27.0, ShownDecimals.Two)[1])
    }

    @Test
    fun theLastGrade_neverStartsBelowItsThreshold() {
        val scale = scaleOf(0.5, 0.1)

        assertEquals(listOf("67 – 134", "14 – 67"), rangesOf(scale, 134.0, ShownDecimals.Whole))
        assertEquals("13.4 – 67", rangesOf(scale, 134.0, ShownDecimals.One)[1])
    }

    @Test
    fun theBestRange_endsWithTheTotalAsTyped() =
        assertEquals("25 – 27.5", rangesOf(scaleOf(0.9, 0.0), 27.5, ShownDecimals.Whole).first())
}
