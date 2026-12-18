package de.felixlf.gradingscale2.features.rubric.components.share

/** One entry of the pie's text alternative; pure so order and blank-name fallback are unit-testable. */
internal data class GradeShareSummaryItem(
    val name: String,
    // Blank names are flagged rather than replaced here because the "Name missing" text is a resource.
    val isNameMissing: Boolean,
    val shareOfTotal: Double,
    val note: GradeShareNote,
)
