package de.felixlf.gradingscale2.entities.features.export

/** A criterion the teacher grades. [mainName] names the one it belongs to, null for a main criterion itself. */
data class GradedCriterion(
    val name: String,
    val mainName: String?,
)
