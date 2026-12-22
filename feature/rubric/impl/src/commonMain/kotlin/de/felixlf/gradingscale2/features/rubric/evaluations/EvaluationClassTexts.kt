package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_option
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_students
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_no_students
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationClassOption
import de.felixlf.gradingscale2.features.rubric.editor.studentsText
import de.felixlf.gradingscale2.features.rubric.grading.nameOrMissing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** "6 students: Anna Becker, Emre Yilmaz, …"; "No students yet" for an empty class. */
@Composable
internal fun classStudentsText(option: EvaluationClassOption): String = if (option.studentCount == 0) {
    classStudentCountText(option)
} else {
    pluralStringResource(
        Res.plurals.rubric_evaluation_class_students,
        option.studentCount,
        option.studentCount,
        option.studentNames.joinToString(", "),
    )
}

/** "6 students"; "No students yet" for an empty class. */
@Composable
internal fun classStudentCountText(option: EvaluationClassOption): String =
    if (option.studentCount == 0) stringResource(Res.string.rubric_evaluation_no_students) else studentsText(option.studentCount)

/** The desktop dropdown's value and menu row: "9b · 6 students". */
@Composable
internal fun classOptionText(option: EvaluationClassOption): String =
    stringResource(Res.string.rubric_evaluation_class_option, nameOrMissing(option.name), classStudentCountText(option))

/** "Name missing" is marked in the error colour, as in the lists; null = no class chosen. */
@Composable
internal fun classNameColor(option: EvaluationClassOption?): Color =
    if (option?.isNameMissing == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
