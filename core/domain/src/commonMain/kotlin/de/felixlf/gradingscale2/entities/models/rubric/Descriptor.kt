package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.serialization.Serializable

/**
 * Optional descriptor text for a leaf criterion at a given level.
 * Blank [text] falls back to the level or grade name during grading.
 */
@Serializable
data class Descriptor(
    val rubricId: String,
    val criterionId: String,
    val levelKey: String,
    val text: String,
)
