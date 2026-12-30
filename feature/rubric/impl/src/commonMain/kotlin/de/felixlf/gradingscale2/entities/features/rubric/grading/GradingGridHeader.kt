package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.rubric.QuickPercent

/** What a header cell (column header or sticky row header) shows; texts with "%" or "of" are composed in the UI. */
internal sealed interface GradingGridHeader {
    val key: String

    /**
     * A level: "1" / "15" (the badge) and the full name only when it says more ("15 (1+)", custom "Excellent"), so a
     * German scale never reads "1 · 1" (OQ-4); the same three lines in both orientations.
     */
    data class Level(
        override val key: String,
        val badgeText: String,
        val fullName: String?,
        val startPercent: Int,
        val endPercent: Int,
    ) : GradingGridHeader

    /**
     * A leaf: rows show "60% of Vocabulary" and "18% of final grade", swapped columns "Vocabulary" or "Top level" and the
     * share. [parentName] / [weightInParentText] are null for a directly graded main. [canClear] = graded for the
     * calculator, or [isDamaged] (a stored grade that cannot be read) or [isLevelGone]. [quickPercent] is the selected one
     * of the two quick buttons, null if none is.
     */
    data class Leaf(
        override val key: String,
        val name: String,
        val parentName: String?,
        val weightInParentText: String?,
        val shareText: String,
        val canClear: Boolean,
        val isDamaged: Boolean = false,
        val isLevelGone: Boolean = false,
        val quickPercent: QuickPercent? = null,
    ) : GradingGridHeader
}
