package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlinx.collections.immutable.ImmutableList

/** One class of the "New evaluation" form: only active classes are offered (spec §5.2), names in A–Z order. */
internal data class EvaluationClassOption(
    val classId: String,
    val name: String,
    val studentNames: ImmutableList<String>,
) {
    val studentCount: Int = studentNames.size
    val isNameMissing: Boolean = name.isBlank()
}
