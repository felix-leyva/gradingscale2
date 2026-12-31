package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.models.TableHeaders
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExportExamTableUIStateTest {

    private val testGradeScale = GradeScale(
        id = "test-1",
        gradeScaleName = "Math Exam",
        totalPoints = 20.0,
        grades = persistentListOf(
            Grade(namedGrade = "A", percentage = 0.90, idOfGradeScale = "test-1", nameOfScale = "Math Exam", uuid = "g1"),
            Grade(namedGrade = "B", percentage = 0.80, idOfGradeScale = "test-1", nameOfScale = "Math Exam", uuid = "g2"),
            Grade(namedGrade = "F", percentage = 0.00, idOfGradeScale = "test-1", nameOfScale = "Math Exam", uuid = "g3"),
        ),
    )

    private val sampleRowsDescending = persistentListOf(
        ExamTableRow("A", minPointsText = "18", maxPointsText = "20", minPercentage = 90.0, maxPercentage = 100.0),
        ExamTableRow("B", minPointsText = "16", maxPointsText = "18", minPercentage = 80.0, maxPercentage = 90.0),
        ExamTableRow("F", minPointsText = "0", maxPointsText = "16", minPercentage = 0.0, maxPercentage = 80.0),
    )

    @Test
    fun derivedProperties_whenGradeScaleProvided() {
        val options = TableExportOptions(includePercentage = true, showAsRange = false, sortDescending = true)
        val state = ExportExamTableUIState(
            gradeScale = testGradeScale,
            totalPoints = 20.0,
            options = options,
            headers = TableHeaders("Grade", "Points", "%"),
            rows = sampleRowsDescending,
        )

        assertTrue(state.hasScale)
        assertEquals("Math Exam", state.scaleName)
        assertFalse(state.isEmpty)
        assertTrue(state.canExport)
        assertEquals(3, state.rows.size)

        // First row (Grade A)
        assertEquals("A", state.rows[0].gradeName)
        assertEquals("18", state.rows[0].minPointsText)
        assertEquals("20", state.rows[0].maxPointsText)

        // Last row (Grade F)
        assertEquals("F", state.rows[2].gradeName)
        assertEquals("0", state.rows[2].minPointsText)
    }

    @Test
    fun derivedRows_respectsSortAscending() {
        val options = TableExportOptions(sortDescending = false)
        val rowsAscending = persistentListOf(
            ExamTableRow("F", minPointsText = "0", maxPointsText = "16", minPercentage = 0.0, maxPercentage = 80.0),
            ExamTableRow("B", minPointsText = "16", maxPointsText = "18", minPercentage = 80.0, maxPercentage = 90.0),
            ExamTableRow("A", minPointsText = "18", maxPointsText = "20", minPercentage = 90.0, maxPercentage = 100.0),
        )
        val state = ExportExamTableUIState(
            gradeScale = testGradeScale,
            totalPoints = 20.0,
            options = options,
            rows = rowsAscending,
        )

        assertEquals("F", state.rows[0].gradeName)
        assertEquals("B", state.rows[1].gradeName)
        assertEquals("A", state.rows[2].gradeName)
    }

    @Test
    fun derivedProperties_whenNoGradeScale() {
        val state = ExportExamTableUIState(gradeScale = null)

        assertFalse(state.hasScale)
        assertEquals("", state.scaleName)
        assertTrue(state.isEmpty)
        assertFalse(state.canExport)
        assertTrue(state.rows.isEmpty())
    }
}
