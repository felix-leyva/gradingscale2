package de.felixlf.gradingscale2.entities.features.rubric.students

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class EvaluationUIState(
    val isLoading: Boolean,
    /** Deleted elsewhere, or by our own Delete before the pop. */
    val isMissing: Boolean = false,
    val evaluationId: String = "",
    val name: String = "",
    val groupName: String = "",
    val students: ImmutableList<StudentStatusItem> = persistentListOf(),
    /** Delete running (and kept after success, while the entry pops). */
    val isBusy: Boolean = false,
) {
    val isNameMissing: Boolean = name.isBlank()
    /** null while any status is unknown (rubric or scale missing): "0 of 6 done" would be wrong, so only the count shows. */
    val doneCount: Int? = students.takeIf { list -> list.none { it.status == null } }?.count { it.isDone }
    val firstStudentId: String? = students.firstOrNull()?.studentId
    val canStartGrading: Boolean = firstStudentId != null && !isBusy

    companion object {
        val Loading = EvaluationUIState(isLoading = true)
    }
}
