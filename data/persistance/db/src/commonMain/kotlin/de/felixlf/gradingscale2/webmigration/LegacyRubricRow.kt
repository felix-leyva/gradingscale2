package de.felixlf.gradingscale2.webmigration

/** One rubric as it is written, and the parts of it that are not. */
internal data class LegacyRubricRow(
    val row: LegacyRubric,
    val skipped: List<LegacySkip>,
)
