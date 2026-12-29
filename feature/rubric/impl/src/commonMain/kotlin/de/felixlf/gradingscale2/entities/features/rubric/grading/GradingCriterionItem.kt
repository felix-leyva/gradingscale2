package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.ImmutableList

/** One grey card: a main criterion with its leaves (a main without subs is its own single leaf). */
internal data class GradingCriterionItem(
    val criterionId: String,
    val name: String,
    /** "30", formatted like the editor's weights. */
    val weightText: String,
    /** Main without subs: the header says "Graded directly" and there is one inner card (board). */
    val isGradedDirectly: Boolean,
    val isComplete: Boolean,
    /** MainCriterionResult counts: the desktop group row's "2 of 3 graded" while incomplete. */
    val gradedCount: Int,
    val totalCount: Int,
    /** Only when complete and not graded directly: "92" (gradedPercentText) and the grade name (null without a band). */
    val subtotalPercentText: String?,
    val subtotalGradeName: String?,
    val leaves: ImmutableList<GradingLeafItem>,
    val damagedCount: Int = 0,
    val levelGoneCount: Int = 0,
) {
    val showsSubtotal: Boolean = subtotalPercentText != null
}
