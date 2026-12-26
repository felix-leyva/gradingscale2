package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.ImmutableList

/** One white card and its level sheet. */
internal data class GradingLeafItem(
    val criterionId: String,
    val name: String,
    /** Effective weight, "20" → "20% of final grade". */
    val shareText: String,
    /** Own weight within its main ("60" → "60% of Vocabulary" on desktop); the main's weight for a directly graded main. */
    val weightText: String,
    /** null = not graded for the calculator (also a stored grade whose level is gone and that has no exact value). */
    val choice: GradingLeafChoice?,
    /** Best first; the sheet's rows and #23's grid cells. */
    val options: ImmutableList<GradingLevelOption>,
    /** A grade is stored but cannot be read: no [choice], and the teacher is asked to choose again. */
    val isDamaged: Boolean = false,
)
