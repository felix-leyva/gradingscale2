package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import kotlinx.collections.immutable.ImmutableList

/** One white card and its level sheet. */
internal data class GradingLeafItem(
    val criterionId: String,
    val name: String,
    /** Effective weight, "20" → "20% of final grade". */
    val shareText: String,
    /** Own weight within its main ("60" → "60% of Vocabulary" on desktop); the main's weight for a directly graded main. */
    val weightText: String,
    /** null = not graded for the calculator (also a damaged grade and one whose level is gone). */
    val choice: GradingLeafChoice?,
    /** Best first; the sheet's rows and #23's grid cells. */
    val options: ImmutableList<GradingLevelOption>,
    /** A grade is stored but cannot be read: no [choice], and the teacher is asked to choose again. */
    val isDamaged: Boolean = false,
    /** A grade is stored, but its level is gone: no [choice], and the teacher is asked to choose again. */
    val isLevelGone: Boolean = false,
    /** The stored exact value is one of the quick buttons; tapped or typed makes no difference. */
    val quickPercent: QuickPercent? = null,
) {
    /** A damaged grade and one whose level is gone show no [choice], yet the teacher can remove them. */
    val canClear: Boolean = choice != null || isDamaged || isLevelGone
}
