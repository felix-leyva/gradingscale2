package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.ImmutableList

/** The result bar and the calculation sheet of one student. */
internal data class GradingResultSummary(
    /** RubricResult.isFinal → "FINAL RESULT", else "PROVISIONAL". */
    val isFinal: Boolean,
    val gradedCount: Int,
    val totalCount: Int,
    /** null → "–". */
    val percentText: String?,
    /** The same result as [percentText] with always two decimals: the sum of the points in [rows] can be checked with it. */
    val calculationPercentText: String?,
    /** Full name, e.g. "15 (1+)". */
    val gradeName: String?,
    /** The big serif text, e.g. "15" (OQ-2). */
    val gradeBadgeText: String?,
    val rows: ImmutableList<GradingCalculationRow>,
    /** Sum of the main weights for the desktop "Total" row ("100" for a valid rubric); half up like every weight. */
    val totalWeightText: String,
) {
    /** "Grade · 15 (1+)" only when the badge does not already say it all. */
    val showsFullGradeName: Boolean = gradeName != null && gradeName != gradeBadgeText
}
