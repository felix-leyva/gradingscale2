package de.felixlf.gradingscale2.entities.features.rubric.grading

/** One row of the level sheet (and one cell of #23's grid). */
internal data class GradingLevelOption(
    val levelKey: String,
    val badgeText: String,
    val rampIndex: Int?,
    val text: String,
    /** Italic text and "From the grade scale" in grade mode. */
    val isFallback: Boolean,
    val levelName: String,
    val isGradeLevel: Boolean,
    /** Whole percents, like the descriptor editor's columns. */
    val startPercent: Int,
    val endPercent: Int,
    val isSelected: Boolean,
    /** Selected with an exact value → " · entered 88%". */
    val enteredPercentText: String?,
)
