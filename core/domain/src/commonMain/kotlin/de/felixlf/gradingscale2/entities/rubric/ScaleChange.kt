package de.felixlf.gradingscale2.entities.rubric

/** Result of a change of the scale or of the levels: the new working copy plus a semantic outcome the UI maps to its message. */
data class ScaleChange(
    val draft: RubricDraft,
    val outcome: ScaleChangeOutcome,
)
