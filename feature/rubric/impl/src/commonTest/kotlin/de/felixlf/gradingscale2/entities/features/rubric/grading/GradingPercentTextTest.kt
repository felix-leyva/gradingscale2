package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.ANNA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.JONAS
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItems
import de.felixlf.gradingscale2.utils.gradedPercentText
import kotlin.test.Test
import kotlin.test.assertEquals

class GradingPercentTextTest {
    /** The formatter itself is tested in :core:ui (GradedPercentTextTest); this pins the rubric's use of it. */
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
