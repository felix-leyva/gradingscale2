package de.felixlf.gradingscale2.utils

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

class GradedPointsTextTest {

    private fun scale(vararg grades: Pair<String, Double>) = GradeScale(
        id = "g",
        gradeScaleName = "Scale",
        totalPoints = 10.0,
        grades = grades
            .map { (name, percentage) -> Grade(name, percentage, idOfGradeScale = "g", nameOfScale = "Scale", uuid = name) }
            .toPersistentList(),
    )

    private val grundschule = scale("1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.0)

    @Test
    fun `points are rounded half up while that keeps the grade`() {
        assertEquals("8.1", grundschule.gradedPointsText(8.1, 10.0))
        assertEquals("6.67", grundschule.gradedPointsText(20.0 / 3.0, 10.0))
        assertEquals("80.5", grundschule.gradedPointsText(80.499999, 100.0))
    }

    @Test
    fun `points are cut when rounding would reach a threshold they have not`() {
        assertEquals("80.99", grundschule.gradedPointsText(80.999, 100.0))
        assertEquals("8.09", grundschule.gradedPointsText(8.0999, 10.0))
    }

    @Test
    fun `a minimum with three decimals reads as a value that earns the grade`() {
        // 0.67 of 10.5 is 7.035: "7.03" typed back would be grade 4.
        assertEquals("7.04", grundschule.gradedPointsText(0.67 * 10.5, 10.5))
    }

    @Test
    fun `a minimum that neither rounding nor cutting keeps is rounded up`() {
        val thirds = scale("a" to 1.0 / 3.0, "b" to 0.0)

        assertEquals("3.34", thirds.gradedPointsText(10.0 / 3.0, 10.0))
    }

    @Test
    fun `further decimals appear only when every two-decimal text misleads`() {
        // Grade "b" spans 7.0341 to 7.0349 points: 7.03 is below it and 7.04 above.
        val narrow = scale("a" to 0.70349, "b" to 0.70341, "c" to 0.0)

        assertEquals("7.0342", narrow.gradedPointsText(7.0342, 10.0))
    }

    @Test
    fun `without points or a total the text is still a number`() {
        assertEquals("0", grundschule.gradedPointsText(0.0, 0.0))
    }
}
