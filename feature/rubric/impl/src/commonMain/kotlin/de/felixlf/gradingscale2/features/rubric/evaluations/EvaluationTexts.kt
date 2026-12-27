package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_percent
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_named
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_no_students
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_students_done
import de.felixlf.gradingscale2.core.ui.resources.rubric_roster_left_class
import de.felixlf.gradingscale2.core.ui.resources.rubric_roster_left_class_unnamed
import de.felixlf.gradingscale2.core.ui.resources.rubric_student_status_graded
import de.felixlf.gradingscale2.core.ui.resources.rubric_student_status_not_started
import de.felixlf.gradingscale2.core.ui.resources.rubric_unreadable_grades
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.features.rubric.editor.studentsText
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val SEPARATOR = " · "

/**
 * "Class 9b" (OQ-10: stored as typed, shown with the boards' prefix); null for a blank name, which is then hidden. A name
 * that already says it ("Class 8B", "Chemistry class") stands alone.
 */
@Composable
internal fun classText(className: String): String? {
    if (className.isBlank()) return null
    val prefixed = stringResource(Res.string.rubric_evaluation_class_named, className)
    val classWord = stringResource(Res.string.rubric_evaluation_class_label)
    return if (className.containsWord(classWord)) className else prefixed
}

private fun String.containsWord(word: String): Boolean =
    split(*WORD_SEPARATORS).any { it.equals(word, ignoreCase = true) }

private val WORD_SEPARATORS = charArrayOf(' ', '-', '_', '.', ',', ':', '(', ')')

/** Over the students who left the class but keep their grades (§5.5): "No longer in 9b", or "… in this class" (OQ-10). */
@Composable
internal fun leftClassText(className: String): String = if (className.isBlank()) {
    stringResource(Res.string.rubric_roster_left_class_unnamed)
} else {
    stringResource(Res.string.rubric_roster_left_class, className)
}

/** Pluralised by the total, as on the boards ("2 of 6 students done"). */
@Composable
internal fun studentsDoneText(doneCount: Int, totalCount: Int): String =
    pluralStringResource(Res.plurals.rubric_evaluation_students_done, totalCount, doneCount, totalCount)

/**
 * Subtitle of a list row and of the evaluation header: "Class 9b · Oral exam · 2 of 6 students done"; unknown results
 * show the count only ("Class 9b · Oral exam · 6 students"), no students "Class 9b · Oral exam · No students yet". A
 * [rubricName] of null = the rubric is gone.
 */
@Composable
internal fun evaluationSubtitle(className: String, rubricName: String?, studentCount: Int, doneCount: Int?): String = listOfNotNull(
    classText(className),
    rubricName?.let { nameOrMissing(it) },
    evaluationProgressText(studentCount, doneCount),
).joinToString(SEPARATOR)

/** "2 of 6 students done"; "6 students" while any result is unknown (doneCount null), "No students yet" without any. */
@Composable
internal fun evaluationProgressText(studentCount: Int, doneCount: Int?): String = when {
    studentCount == 0 -> stringResource(Res.string.rubric_evaluation_no_students)
    doneCount == null -> studentsText(studentCount)
    else -> studentsDoneText(doneCount, studentCount)
}

/**
 * The status line of boards 03 / 06: "87.7%", "3 of 6 graded", "Not started" or "1 grade can't be read"; null when
 * results are unknown.
 */
@Composable
internal fun studentStatusText(item: StudentStatusItem): String? = when (val status = item.status) {
    is StudentGradingStatus.Complete -> stringResource(Res.string.rubric_criteria_weight_percent, item.percentText.orEmpty())
    is StudentGradingStatus.InProgress -> stringResource(Res.string.rubric_student_status_graded, status.gradedCount, status.totalCount)
    is StudentGradingStatus.Unreadable -> unreadableGradesText(status.unreadableCount)
    StudentGradingStatus.NotStarted -> stringResource(Res.string.rubric_student_status_not_started)
    null -> null
}

/** "1 grade can't be read", for stored grades that are damaged. */
@Composable
internal fun unreadableGradesText(count: Int): String = pluralStringResource(Res.plurals.rubric_unreadable_grades, count, count)
