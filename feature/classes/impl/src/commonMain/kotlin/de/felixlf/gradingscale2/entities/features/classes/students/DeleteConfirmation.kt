package de.felixlf.gradingscale2.entities.features.classes.students

import kotlinx.collections.immutable.ImmutableList

/**
 * The spec §7 question before grades are deleted. [classNames] = active classes A–Z (OQ-10 A, archived ones are hidden
 * like everywhere else); [gradedEvaluationCount] ≥ 1 is the count DeleteStudentUseCase asked to confirm.
 */
internal data class DeleteConfirmation(
    val studentName: String,
    val classNames: ImmutableList<String>,
    val gradedEvaluationCount: Int,
)
