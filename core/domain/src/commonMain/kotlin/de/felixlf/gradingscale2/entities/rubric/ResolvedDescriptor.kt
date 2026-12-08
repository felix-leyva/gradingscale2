package de.felixlf.gradingscale2.entities.rubric

/**
 * Resolved descriptor text for grading display, indicating whether it fell back to the level name.
 */
data class ResolvedDescriptor(
    val text: String,
    val isFallback: Boolean,
)
