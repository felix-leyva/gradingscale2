package de.felixlf.gradingscale2.features.rubric.components.levels

/** One read-only grade row; whole percents because one-per-grade levels are quantised already (spec §6). */
internal data class GradeLevelRow(
    /** RubricLevel.key (the grade's uuid). */
    val key: String,
    /** Full grade name; wraps in the list and is never ellipsised. */
    val name: String,
    /** [gradeBadgeText] of [name] (OQ-2), so "15 (1+)" fits the 32 dp circle as "15". */
    val badge: String,
    val startPercent: Int,
    val endPercent: Int,
)
