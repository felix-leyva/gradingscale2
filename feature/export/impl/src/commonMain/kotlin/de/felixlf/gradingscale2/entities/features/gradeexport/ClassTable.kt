package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.features.export.TableCell
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.rubric.RosterOrder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** One row for each student of any of the evaluations, and for each evaluation the grade and the percentage. */
internal object ClassTable {
    fun of(evaluations: ImmutableList<EvaluationGrades>, texts: TableTexts): SheetTable {
        val studentsByEvaluation = evaluations.map { evaluation -> evaluation.students.associateBy { it.rosterStudent.student.id } }
        val columns = numbered(evaluations.map { it.evaluationName }).flatMap { listOf(it, "$it ${texts.percent}") }
        return SheetTable(
            header = (listOf(texts.student) + columns).map(::textCell).toImmutableList(),
            rows = studentsOf(evaluations).map { (student) ->
                (listOf(textCell(student.name)) + studentsByEvaluation.flatMap { gradeCells(it[student.id]) }).toImmutableList()
            }.toImmutableList(),
        )
    }

    private fun gradeCells(student: StudentGrades?): List<TableCell> = listOf(textCell(student?.gradeName), percentCell(student))

    /** By id, as namesakes are two students. Who left the class is at the end, unless one evaluation still lists them as a member. */
    private fun studentsOf(evaluations: ImmutableList<EvaluationGrades>): ImmutableList<RosterStudent> = RosterOrder.of(
        roster = evaluations.flatMap { evaluation -> evaluation.students.map { it.rosterStudent } }
            .sortedBy { it.leftClass }
            .distinctBy { it.student.id }
            .toImmutableList(),
        gradedStudentIds = null,
    )

    /** "Test", "Test (2)": a second column of the same name could not be told apart. */
    private fun numbered(names: List<String>): List<String> = names.mapIndexed { index, name ->
        val number = names.take(index).count { it == name } + 1
        if (number > 1) "$name ($number)" else name
    }
}
