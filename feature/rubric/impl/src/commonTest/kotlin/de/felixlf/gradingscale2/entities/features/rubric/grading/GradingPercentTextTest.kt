package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.ANNA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.JONAS
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItems
import kotlin.test.Test
import kotlin.test.assertEquals

class GradingPercentTextTest {
    @Test
    fun gradedPercentText_cutsTheGradedValue() {
        assertEquals("91", 0.9099999999999999.gradedPercentText())
        assertEquals("92", 0.9199999999999999.gradedPercentText())
        assertEquals("87.7", 0.877.gradedPercentText())
        assertEquals("74.15", 0.7415.gradedPercentText())
        assertEquals("80.99", 0.80999.gradedPercentText())
        assertEquals("81", 0.8099999999999999.gradedPercentText())
        assertEquals("100", 1.0.gradedPercentText())
        assertEquals("0", 0.0.gradedPercentText())
    }

    @Test
    fun gradedPercentText_typedExactValue_readsAsTyped() {
        // "91.99" parses to 0.9198999999999999: a plain cut would show "91.98".
        assertEquals("91.99", 0.9198999999999999.gradedPercentText())
        assertEquals("72.12", 0.7212000000000001.gradedPercentText())
        assertEquals("88", 0.88.gradedPercentText())
    }

    @Test
    fun gradedPercentText_equalsTheStudentListText() {
        val results = GradingTestFixtures.results()
        StudentStatusItems.of(GradingTestFixtures.evaluation, results)
            .filter { it.studentId == ANNA || it.studentId == JONAS }
            .forEach { item ->
                val percentage = results.resultForStudent(item.studentId)?.result?.finalPercentage
                assertEquals(item.percentText, percentage?.gradedPercentText())
            }
    }

    @Test
    fun pointsText_roundsHalfUp() {
        assertEquals("27.6", 0.27599999999999997.pointsText())
        assertEquals("22.05", 0.2205.pointsText())
        assertEquals("32.11", 0.32105.pointsText())
        assertEquals("21.01", 0.21009.pointsText())
        assertEquals("27", 0.27.pointsText())
    }
}
