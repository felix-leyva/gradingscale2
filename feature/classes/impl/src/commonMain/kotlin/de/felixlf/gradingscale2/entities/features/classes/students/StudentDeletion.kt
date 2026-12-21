package de.felixlf.gradingscale2.entities.features.classes.students

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Delete student with its confirmation (spec §7), split out of AllStudentsUIModelImpl. One delete at a time, so a
 * double tap cannot ask twice. Owns no state: it reads and updates the UIModel's [local] state and runs on the
 * UIModel's [scope]. A result that arrives after another student was opened (or the sheet closed) belongs to the
 * previous student: its snackbar is already shown by StudentActions, and the open student's state is left alone.
 */
internal class StudentDeletion(
    private val scope: CoroutineScope,
    private val local: MutableStateFlow<AllStudentsLocalState>,
    private val studentActions: StudentActions,
) {
    /** "Delete student": asks with 0, so a student with grades turns into the confirmation instead of being deleted. */
    fun delete(studentId: String, studentName: String) = run(studentId, studentName, confirmedGradedEvaluations = 0)

    /** "Delete student" in the confirmation: deletes the count the teacher saw; more grades meanwhile → asks again. */
    fun confirm(studentId: String, studentName: String) {
        val confirmed = local.value.confirmCount ?: return
        run(studentId, studentName, confirmed)
    }

    fun cancel() = local.update { it.copy(confirmCount = null) }

    private fun run(studentId: String, studentName: String, confirmedGradedEvaluations: Int) {
        if (local.value.isDeleting) return
        local.update { it.copy(isDeleting = true) }
        scope.launch {
            val outcome = studentActions.delete(studentId, studentName, confirmedGradedEvaluations)
            local.update { state -> if (state.selectedId == studentId) stateAfter(state, outcome) else state }
        }
    }

    private fun stateAfter(state: AllStudentsLocalState, outcome: DeleteOutcome): AllStudentsLocalState = when (outcome) {
        DeleteOutcome.Deleted, DeleteOutcome.Gone -> AllStudentsLocalState(query = state.query)
        is DeleteOutcome.NeedsConfirmation -> state.copy(confirmCount = outcome.gradedEvaluationCount, isDeleting = false)
        DeleteOutcome.Failed -> state.copy(confirmCount = null, isDeleting = false)
    }
}
