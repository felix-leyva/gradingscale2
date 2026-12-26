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

    private fun gradeFor(points: Double): String = GradeScaleCalculatorUIState(
        selectedGradeScale = scale,
        currentPercentage = points / 10.0,
        totalPoints = 10.0,
        gradeScalesNamesWithId = persistentListOf(),
    ).gradeName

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
