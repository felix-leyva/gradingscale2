package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class EvaluationUIState(
    val isLoading: Boolean,
    /** Deleted elsewhere, or by our own Delete before the pop. */
    val isMissing: Boolean = false,
    val evaluationId: String = "",
    val name: String = "",
    /** Target of "Edit class"; [className] names it in the subtitle and the roster header. */
    val classId: String = "",
    val className: String = "",
    /** null = the rubric is gone. */
    val rubricName: String? = null,
    /** Read-only: the roster follows the class (§5.5). In RosterOrder, leavers without a grade left out. */
    val students: ImmutableList<StudentStatusItem> = persistentListOf(),
    /** Delete running (and kept after success, while the entry pops). */
    val isBusy: Boolean = false,
) {
    val isNameMissing: Boolean = name.isBlank()

    /** null while any status is unknown (rubric or scale missing): "0 of 6 done" would be wrong, so only the count shows. */
    val doneCount: Int? = students.takeIf { list -> list.none { it.status == null } }?.count { it.isDone }

    /** The rubric or its scale is gone: grading could only say so. */
    val isUnavailable: Boolean = students.any { it.status == null }

    /** Without students or results there is no table. */
    val canExport: Boolean = students.isNotEmpty() && !isUnavailable

    /** The same student as "Start" / "Continue" in the list; null = all are done, nobody is there, or [isUnavailable]. */
    val nextStudent: NextStudent? = students
        .takeUnless { isUnavailable }
        ?.firstOrNull { !it.isDone }
        ?.let { NextStudent(studentId = it.studentId, name = it.name) }

    /** A grade that cannot be read was given once, so that student counts too. */
    val isStarted: Boolean = students.any { it.isDone || it.isUnreadable || it.status is StudentGradingStatus.InProgress }

    /** Without students it stays, switched off: it says what comes next. */
    val showsGradingButton: Boolean = students.isEmpty() || nextStudent != null
    val canStartGrading: Boolean = nextStudent != null && !isBusy

    companion object {
        val Loading = EvaluationUIState(isLoading = true)
    }
}
