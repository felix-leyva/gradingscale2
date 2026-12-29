package de.felixlf.gradingscale2.entities.features.rubric.grading

/** The footnote for grades whose level is gone (v2 18). */
internal data class GradingLevelGoneNote(
    /** Only when all of them lost one and the same level and a stored scale still knows its name. */
    val levelName: String?,
    val gradeCount: Int,
)
