package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.features.export.TableCell
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.rubric.RosterOrder
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** One row for each student of any of the evaluations, and for each evaluation the grade and the percentage. */
internal object ClassTable {
    fun of(evaluations: ImmutableList<EvaluationGrades>, texts: TableTexts, rounding: ResultRounding): SheetTable {
        val cellsByEvaluation = evaluations.map { evaluation ->
            evaluation.students.associate { it.rosterStudent.student.id to gradeCells(it, evaluation, rounding) }
        }
        val columns = numbered(evaluations.map { it.evaluationName }).flatMap { listOf(it, "$it ${texts.percent}") }
        return SheetTable(
            header = (listOf(texts.student) + columns).map(::textCell).toImmutableList(),
            rows = studentsOf(evaluations).map { (student) ->
                (listOf(textCell(student.name)) + cellsByEvaluation.flatMap { it[student.id] ?: noCells }).toImmutableList()
            }.toImmutableList(),
        )
    }

    /** The grade and the percentage of who is not listed in an evaluation. */
    private val noCells: List<TableCell> = List(2) { textCell(null) }

    private fun gradeCells(student: StudentGrades, evaluation: EvaluationGrades, rounding: ResultRounding): List<TableCell> =
        listOf(gradeCell(student.gradeName), percentCell(student, evaluation.gradeScale, rounding))

    /** By id, as namesakes are two students. Who left the class is at the end, unless one evaluation still lists them as a member. */
    private fun studentsOf(evaluations: ImmutableList<EvaluationGrades>): ImmutableList<RosterStudent> = RosterOrder.of(
        roster = evaluations.flatMap { evaluation -> evaluation.students.map { it.rosterStudent } }
            .sortedBy { it.leftClass }
            .distinctBy { it.student.id }
            .toImmutableList(),
        gradedStudentIds = null,
    )

    /** "Test", "Test (2)": a second column of the same name could not be told apart. */
    private fun numbered(names: List<String>): List<String> = names.foldIndexed(emptyList()) { index, columns, name ->
        columns + if (name in names.take(index)) freeName(name, taken = names + columns) else name
    }

    /** An evaluation may be called "Test (2)" itself, so that number is not free for a second "Test". */
    private fun freeName(name: String, taken: List<String>): String = generateSequence(2) { it + 1 }
        .map { "$name ($it)" }
        .first { it !in taken }
}
