package de.felixlf.gradingscale2.entities.features.gradeexport

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class ClassExportUIState(
    val step: ClassExportStep = ClassExportStep.ChooseEvaluations,
    val className: String = "",
    val evaluations: ImmutableList<ClassExportItem> = persistentListOf(),
    val isLoading: Boolean = true,
    val hasGrades: Boolean = false,
    val hasReadFailed: Boolean = false,
    /** A dialog of the system is open, or a file is being written. */
    val isBusy: Boolean = false,
    val error: TableExportError? = null,
) {
    val selectedCount: Int = evaluations.count { it.isSelected }
    val canContinue: Boolean = selectedCount > 0
    val canDeliver: Boolean = hasGrades && !isBusy
}
