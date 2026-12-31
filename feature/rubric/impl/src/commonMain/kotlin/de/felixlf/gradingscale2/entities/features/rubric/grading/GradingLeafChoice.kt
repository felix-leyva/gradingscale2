package de.felixlf.gradingscale2.entities.features.rubric.grading

/** What a graded leaf shows: the chosen (or exact-value) level and its descriptor. */
internal data class GradingLeafChoice(
    val levelKey: String,
    /** First word of the grade name in grade mode ("15" for "15 (1+)"), the 1-based level number in custom mode. */
    val badgeText: String,
    /** null = grade circle (primaryContainer), else the level ramp square (OQ-3). */
    val rampIndex: Int?,
    /** The descriptor, or the level name when it is blank (DescriptorResolver). */
    val text: String,
    val isFallback: Boolean,
    /** "1" / "15 (1+)" / custom name: the "Grade 1" line of a directly graded main. */
    val levelName: String,
    val isGradeLevel: Boolean,
    /** The exact value as it was typed, never with fewer decimals: "88" → "Some slight errors · 88%". */
    val exactPercentText: String?,
)
