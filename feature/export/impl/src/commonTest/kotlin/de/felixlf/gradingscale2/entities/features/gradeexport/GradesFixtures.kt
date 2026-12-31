package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.GradedCriterion
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.features.export.TableCell
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

internal object GradesFixtures {
    val texts = TableTexts(student = "Name", percent = "Prozent", grade = "Note", grades = "Noten")

    val german = scale("1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.5, "5" to 0.3, "6" to 0.0)

    fun scale(vararg grades: Pair<String, Double>) = GradeScale(
        id = "scale",
        gradeScaleName = "Scale",
        totalPoints = 100.0,
        grades = grades.map { (name, start) ->
            Grade(
                namedGrade = name,
                percentage = start,
                nameOfScale = "Scale",
                uuid = name,
            )
        }.toPersistentList(),
    )

    fun rounding(decimals: ShownDecimals) = CalculationStrategies.resultRounding(CalculationSettings(decimals = decimals))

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
        gradeScale: GradeScale? = german,
    ) = EvaluationGrades(id, name, "9b", criteria.toImmutableList(), students.toList().toImmutableList(), gradeScale)

    /** Header first; a grade is marked with "~" and a number of the app with "#", a text has no mark. */
    fun SheetTable.lines(): List<List<String>> = (listOf(header) + rows).map { row ->
        row.map { cell ->
            when (cell) {
                is TableCell.Text -> cell.text
                is TableCell.Grade -> "~${cell.text}"
                is TableCell.Number -> "#${cell.text}"
            }
        }
    }
}
