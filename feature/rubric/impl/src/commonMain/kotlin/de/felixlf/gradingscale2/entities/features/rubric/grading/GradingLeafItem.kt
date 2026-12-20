package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.ImmutableList

/** One white card and its level sheet. */
internal data class GradingLeafItem(
    val criterionId: String,
    val name: String,
    /** Effective weight, "20" → "20% of final grade". */
    val shareText: String,
    /** null = not graded for the calculator (also a stored grade whose level is gone and that has no exact value). */
    val choice: GradingLeafChoice?,
    /** Best first; the sheet's rows and #23's grid cells. */
    val options: ImmutableList<GradingLevelOption>,
)
