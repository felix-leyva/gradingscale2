package de.felixlf.gradingscale2.entities.features.calculator

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

/** Typed points become `points / total`, which can be a hair below the threshold they stand for (#146). */
class CalculatorThresholdTest {

    private val scale = GradeScale(
        id = "g",
        gradeScaleName = "Grundschule",
        totalPoints = 10.0,
        grades = listOf("1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.5, "5" to 0.23, "6" to 0.01)
            .map { (name, percentage) -> Grade(name, percentage, idOfGradeScale = "g", nameOfScale = "Grundschule", uuid = name) }
            .toPersistentList(),
    )

    private fun stateFor(percentage: Double) = GradeScaleCalculatorUIState(
        selectedGradeScale = scale,
        currentPercentage = percentage,
        totalPoints = 10.0,
        gradeScalesNamesWithId = persistentListOf(),
    )

    private fun gradeFor(points: Double): String = stateFor(points / 10.0).gradeName

    @Test
    fun `the shown percentage never reaches a threshold the grade has not`() {
        val justBelow = stateFor(0.80999)

        assertEquals("3", justBelow.gradeName)
        assertEquals("80.99", justBelow.percentageString)
        assertEquals("80.99 %", justBelow.percentageFormattedWithSymbol)
    }

    @Test
    fun `the shown points never reach a threshold the grade has not`() {
        val justBelow = stateFor(0.80999)

        assertEquals("3", justBelow.gradeName)
        assertEquals("8.09", justBelow.earnedPointsString)
    }

    @Test
    fun `a percentage that counts as the threshold reads as the threshold`() {
        assertEquals("81 %", stateFor(8.1 / 10.0).percentageFormattedWithSymbol)
        assertEquals("91.99 %", stateFor(91.99 / 100.0).percentageFormattedWithSymbol)
    }

    @Test
    fun `points exactly on a threshold get its grade`() {
        assertEquals("2", gradeFor(8.1))
        assertEquals("5", gradeFor(2.3))
        assertEquals("1", gradeFor(9.2))
    }

    @Test
    fun `points below a threshold get the lower grade`() {
        assertEquals("3", gradeFor(8.09))
    }
}
