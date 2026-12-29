package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.features.export.TableCell
import de.felixlf.gradingscale2.utils.gradedPercentText

/*
 * Cells which both tables write alike. A missing value is an empty cell.
 */

internal fun textCell(value: String?): TableCell = TableCell.Text(value.orEmpty())

internal fun percentCell(student: StudentGrades?): TableCell =
    student?.percentage?.let { TableCell.Formatted(it.gradedPercentText()) } ?: textCell(null)
