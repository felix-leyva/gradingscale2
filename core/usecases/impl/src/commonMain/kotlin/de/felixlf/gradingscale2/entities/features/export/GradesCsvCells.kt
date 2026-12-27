package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.rubric.RubricResult
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus

/** The columns of the grades CSV, in file order. A cell without a value is empty text. */
internal class GradesCsvCells(
    private val texts: GradesCsvTexts,
) {
    fun header(): List<CsvCell> = listOf(
        texts.classHeader,
        texts.evaluationHeader,
        texts.rubricHeader,
        texts.subjectHeader,
        texts.studentHeader,
        texts.leftClassHeader,
        texts.statusHeader,
        texts.gradedCriteriaHeader,
        texts.totalCriteriaHeader,
        texts.percentHeader,
        texts.gradeHeader,
    ).map(CsvCell::Text)

    fun row(line: GradesCsvLine): List<CsvCell> = listOf(
        CsvCell.Text(line.evaluation.className),
        CsvCell.Text(line.evaluation.name),
        CsvCell.Text(line.rubric?.name.orEmpty()),
        CsvCell.Text(line.rubric?.subject.orEmpty()),
        CsvCell.Text(line.rosterStudent.student.name),
        CsvCell.Text(if (line.rosterStudent.leftClass) texts.yes else ""),
        CsvCell.Text(statusText(line.status)),
    ) + criteriaCells(line.result) + gradeCells(line.status)

    private fun statusText(status: StudentGradingStatus?): String = when (status) {
        null -> texts.notCalculated
        StudentGradingStatus.NotStarted -> texts.notStarted
        is StudentGradingStatus.InProgress -> texts.inProgress
        is StudentGradingStatus.Complete -> texts.complete
        is StudentGradingStatus.Unreadable -> texts.unreadable
    }

    private fun criteriaCells(result: RubricResult?): List<CsvCell> = if (result == null) {
        emptyCells()
    } else {
        listOf(CsvCell.Count(result.gradedLeafCount), CsvCell.Count(result.totalLeafCount))
    }

    /** A provisional result is not a grade, so percent and grade are written for finished results only. */
    private fun gradeCells(status: StudentGradingStatus?): List<CsvCell> = if (status is StudentGradingStatus.Complete) {
        listOf(CsvCell.Percent(status.percentage), CsvCell.Text(status.grade?.namedGrade.orEmpty()))
    } else {
        emptyCells()
    }

    private fun emptyCells(): List<CsvCell> = listOf(CsvCell.Text(""), CsvCell.Text(""))
}
