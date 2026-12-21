package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import kotlinx.collections.immutable.ImmutableList

/** The student sheet (phone) / side panel (desktop). */
internal data class SelectedStudentState(
    val studentId: String,
    /** Draft while typing, else stored (same pattern as the class name). */
    val name: String,
    val saveStatus: NameSaveStatus,
    /** Active classes A–Z (archived hidden, OQ-12). */
    val classes: ImmutableList<StudentClassChip>,
    /** "Add to a class": active classes the student is not in, A–Z; empty → "Already in every class." */
    val addToOptions: ImmutableList<StudentClassChip>,
    val evaluations: ImmutableList<StudentEvaluationItem>,
    /** StudentDetails.gradedEvaluationCount: the delete confirmation's rule, so the numbers never disagree. */
    val gradedEvaluationCount: Int,
    val deleteConfirmation: DeleteConfirmation? = null,
    val isDeleting: Boolean = false,
) {
    val isNameMissing: Boolean = name.isBlank()
    val classCount: Int = classes.size
    val hasNoEvaluations: Boolean = evaluations.isEmpty()
}
