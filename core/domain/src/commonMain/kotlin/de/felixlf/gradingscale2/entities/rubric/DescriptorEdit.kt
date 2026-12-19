package de.felixlf.gradingscale2.entities.rubric

/** One cell change, keyed by criterion and level so the UI never needs the rubricId (drafts may not have one). */
data class DescriptorEdit(
    val criterionId: String,
    val levelKey: String,
    val text: String,
)
