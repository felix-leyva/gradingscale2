package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Same order as the legend (each main, then its own subs) so the legend and the a11y text never disagree. */
internal fun gradeShareSummaryItems(breakdown: GradeShareBreakdown): ImmutableList<GradeShareSummaryItem> =
    breakdown.orderedShares.map { share ->
        GradeShareSummaryItem(
            name = share.name,
            isNameMissing = share.name.isBlank(),
            shareOfTotal = share.shareOfTotal,
            note = GradeShareNote.from(share),
        )
    }.toImmutableList()
