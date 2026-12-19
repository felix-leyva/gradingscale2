package de.felixlf.gradingscale2.entities.rubric

/** One descriptor slot; ordered criterion-major so "the first empty field" is well defined on phone and desktop. */
data class DescriptorCell(
    val criterionId: String,
    val levelKey: String,
)
