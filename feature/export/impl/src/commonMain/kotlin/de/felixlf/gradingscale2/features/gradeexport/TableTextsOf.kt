package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_column_grade
import de.felixlf.gradingscale2.core.ui.resources.export_column_percent
import de.felixlf.gradingscale2.core.ui.resources.export_column_student
import de.felixlf.gradingscale2.core.ui.resources.export_file_grades
import de.felixlf.gradingscale2.entities.features.gradeexport.TableTexts
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun tableTexts() = TableTexts(
    student = stringResource(Res.string.export_column_student),
    percent = stringResource(Res.string.export_column_percent),
    grade = stringResource(Res.string.export_column_grade),
    grades = stringResource(Res.string.export_file_grades),
)
