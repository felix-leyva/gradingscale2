package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_all_students_meta
import de.felixlf.gradingscale2.core.ui.resources.classes_in_no_class
import de.felixlf.gradingscale2.core.ui.resources.classes_no_class
import de.felixlf.gradingscale2.core.ui.resources.classes_rubric_missing
import de.felixlf.gradingscale2.core.ui.resources.classes_student_grades_in
import de.felixlf.gradingscale2.core.ui.resources.classes_student_in_classes
import de.felixlf.gradingscale2.core.ui.resources.classes_student_no_grades
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_percent
import de.felixlf.gradingscale2.core.ui.resources.rubric_student_status_graded
import de.felixlf.gradingscale2.core.ui.resources.rubric_student_status_not_started
import de.felixlf.gradingscale2.core.ui.resources.rubric_unreadable_grades
import de.felixlf.gradingscale2.entities.features.classes.students.SelectedStudentState
import de.felixlf.gradingscale2.entities.features.classes.students.StudentEvaluationItem
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.features.classes.components.classCountAfterPrepositionText
import de.felixlf.gradingscale2.features.classes.components.evaluationCountAfterPrepositionText
import de.felixlf.gradingscale2.features.classes.components.metaPairText
import de.felixlf.gradingscale2.features.classes.components.studentCountText
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Composable meta lines of All students and the student sheet / panel, so the phone and desktop word them the same.
 */

/** "14 students in 3 classes" under the All students title. */
@Composable
internal fun allStudentsMetaText(totalCount: Int, activeClassCount: Int): String = stringResource(
    Res.string.classes_all_students_meta,
    studentCountText(totalCount),
    classCountAfterPrepositionText(activeClassCount),
)

/** "9b · Spanish club" / "No class" under a student's name. */
@Composable
internal fun studentClassesText(classesText: String?): String = classesText ?: stringResource(Res.string.classes_no_class)

/** "In 2 classes · grades in 2 evaluations" / "In no class · no grades yet" (canvas stMeta). */
@Composable
internal fun selectedStudentMetaText(student: SelectedStudentState): String = metaPairText(
    if (student.classCount > 0) {
        stringResource(Res.string.classes_student_in_classes, classCountAfterPrepositionText(student.classCount))
    } else {
        stringResource(Res.string.classes_in_no_class)
    },
    if (student.gradedEvaluationCount > 0) {
        stringResource(
            Res.string.classes_student_grades_in,
            evaluationCountAfterPrepositionText(student.gradedEvaluationCount),
        )
    } else {
        stringResource(Res.string.classes_student_no_grades)
    },
)

/** "9b · Oral exam, year 9"; a missing rubric reads "9b · Rubric missing". */
@Composable
internal fun studentEvaluationMetaText(item: StudentEvaluationItem): String =
    metaPairText(nameOrMissing(item.className), item.rubricName ?: stringResource(Res.string.classes_rubric_missing))

/**
 * "84%" (rule #21, never the board's "84.0%"), "3 of 6 graded", "Not started", "1 grade can't be read"; null when no result
 * can be computed.
 */
@Composable
internal fun studentEvaluationStatusText(item: StudentEvaluationItem): String? = when (val status = item.status) {
    is StudentGradingStatus.Complete -> item.percentText?.let {
        stringResource(Res.string.rubric_criteria_weight_percent, it.localizedDecimals())
    }
    is StudentGradingStatus.InProgress ->
        stringResource(Res.string.rubric_student_status_graded, status.gradedCount, status.totalCount)
    is StudentGradingStatus.Unreadable ->
        pluralStringResource(Res.plurals.rubric_unreadable_grades, status.unreadableCount, status.unreadableCount)
    StudentGradingStatus.NotStarted -> stringResource(Res.string.rubric_student_status_not_started)
    null -> null
}
