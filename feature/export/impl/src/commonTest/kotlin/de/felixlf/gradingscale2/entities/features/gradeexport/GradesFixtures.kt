package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.GradedCriterion
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.features.export.TableCell
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.toImmutableList

internal object GradesFixtures {
    val texts = TableTexts(student = "Name", percent = "Prozent", grade = "Note", grades = "Noten")

    fun student(
        id: String,
        name: String = id,
        levels: List<String?> = listOf(null),
        percentage: Double? = null,
        grade: String? = null,
        leftClass: Boolean = false,
    ) = StudentGrades(RosterStudent(Student(id, name), leftClass), levels.toImmutableList(), percentage, grade)

    fun evaluation(
        id: String,
        vararg students: StudentGrades,
        name: String = "Name of $id",
        criteria: List<GradedCriterion> = listOf(GradedCriterion("All", null)),
    ) = EvaluationGrades(id, name, "9b", criteria.toImmutableList(), students.toList().toImmutableList())

    /** Header first; a formatted value is marked with "#". */
    fun SheetTable.lines(): List<List<String>> = (listOf(header) + rows).map { row ->
        row.map { cell ->
            when (cell) {
                is TableCell.Text -> cell.value
                is TableCell.Formatted -> "#${cell.value}"
            }
        }
    }
}
