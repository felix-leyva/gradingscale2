package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults

/**
 * Remove flow out of the UIModel: fresh grade check and write in one lock hold, then the Undo snackbar outside the
 * lock, so later edits are not blocked for the snackbar's lifetime. If the entry is popped before the snackbar ends,
 * the Undo is lost with the scope (known limit).
 */
internal class StudentRemoval(
    private val writer: EvaluationWriter,
    private val freshResults: suspend () -> EvaluationResults?,
    private val showUndo: suspend () -> Boolean,
    private val requestConfirmation: (studentId: String) -> Unit,
) {
    /** [confirmed] comes from the confirmation overlay: the teacher accepted that grades are deleted, so no Undo. */
    suspend fun remove(studentId: String, confirmed: Boolean) {
        if (confirmed) writer.edit(EvaluationEdit.RemoveStudent(studentId)) else removeIfUngraded(studentId)
    }

    /**
     * The row status may come from a cached uiState (e.g. right after grading), so grades are re-checked on a fresh
     * read. The removed student and its Undo position come from that same read, not from the UI copy, so Undo
     * re-inserts exactly what was removed. A leaver (no longer in the class) gets no Undo: RestoreStudent would re-add
     * them to the class and so to every sibling evaluation.
     */
    private suspend fun removeIfUngraded(studentId: String) {
        var undo: EvaluationEdit.RestoreStudent? = null
        val removed = writer.edit(EvaluationEdit.RemoveStudent(studentId)) {
            when (val check = checkOf(freshResults(), studentId)) {
                Check.NeedsConfirmation -> {
                    requestConfirmation(studentId)
                    false
                }
                Check.AlreadyGone -> false
                Check.UngradedLeaver -> true
                is Check.Ungraded -> {
                    undo = check.restore
                    true
                }
            }
        }
        val restore = undo
        if (removed && restore != null && showUndo()) writer.edit(restore)
    }

    /** Unknown results (rubric or scale missing) are treated like grades: removing would delete whatever exists. */
    private fun checkOf(results: EvaluationResults?, studentId: String): Check {
        if (results == null) return Check.NeedsConfirmation
        val students = results.evaluation.students
        val index = students.indexOfFirst { it.student.id == studentId }
        val hasGrades = results.resultForStudent(studentId)?.grades?.isNotEmpty() == true
        return when {
            index < 0 -> Check.AlreadyGone
            hasGrades -> Check.NeedsConfirmation
            students[index].leftClass -> Check.UngradedLeaver
            else -> Check.Ungraded(EvaluationEdit.RestoreStudent(students[index].student, index))
        }
    }

    private sealed interface Check {
        data object NeedsConfirmation : Check

        data object AlreadyGone : Check

        data object UngradedLeaver : Check

        data class Ungraded(val restore: EvaluationEdit.RestoreStudent) : Check
    }
}
