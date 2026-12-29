package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.GradedCriterion
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.features.export.TableCell
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** One row per student of one evaluation. The preview and the file show the same table. */
internal object EvaluationTable {
    fun of(grades: EvaluationGrades, showsCriteria: Boolean, texts: TableTexts): SheetTable {
        val criteria = if (showsCriteria) criterionHeaders(grades.criteria) else emptyList()
        return SheetTable(
            header = (listOf(texts.student) + criteria + texts.percent + texts.grade).map(::textCell).toImmutableList(),
            rows = grades.students.map { row(it, grades.criteria.size, showsCriteria) }.toImmutableList(),
        )
    }

    private fun row(student: StudentGrades, criterionCount: Int, showsCriteria: Boolean): ImmutableList<TableCell> {
        val criteria = if (showsCriteria) List(criterionCount) { gradeCell(student.levelNames.getOrNull(it)) } else emptyList()
        return (
            listOf(textCell(student.rosterStudent.student.name)) + criteria + percentCell(student) + gradeCell(student.gradeName)
            ).toImmutableList()
    }

    /** The short name where it is enough, as columns are narrow. */
    private fun criterionHeaders(criteria: ImmutableList<GradedCriterion>): List<String> {
        val countOfName = criteria.groupingBy { it.name }.eachCount()
        return criteria.map { criterion ->
            if (criterion.mainName != null && countOfName.getValue(criterion.name) > 1) {
                "${criterion.mainName}: ${criterion.name}"
            } else {
                criterion.name
            }
        }
    }
}
