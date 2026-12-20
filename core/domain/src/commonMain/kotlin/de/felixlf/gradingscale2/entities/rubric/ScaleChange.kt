package de.felixlf.gradingscale2.entities.rubric

/** Result of a scale switch: the new working copy plus a semantic outcome the UI maps to its snackbar text. */
data class ScaleChange(
    val draft: RubricDraft,
    val outcome: ScaleChangeOutcome,
)
