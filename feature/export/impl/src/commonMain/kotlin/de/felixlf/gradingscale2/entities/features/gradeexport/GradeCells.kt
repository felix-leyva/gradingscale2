package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.features.export.TableCell
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.settings.ResultRounding

/*
 * Cells which both tables write alike. A missing value is an empty cell.
 */

internal fun textCell(value: String?): TableCell = TableCell.Text(value.orEmpty())

/** The name of a grade or level, which a file may write as a number. */
internal fun gradeCell(value: String?): TableCell = value?.let(TableCell::Grade) ?: textCell(null)

/** [gradeScale] is the one of the evaluation the percentage belongs to. */
internal fun percentCell(student: StudentGrades, gradeScale: GradeScale?, rounding: ResultRounding): TableCell =
    student.percentage?.let { TableCell.Number(rounding.percentText(it, gradeScale)) } ?: textCell(null)
