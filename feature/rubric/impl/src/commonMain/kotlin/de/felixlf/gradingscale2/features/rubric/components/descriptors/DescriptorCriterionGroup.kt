package de.felixlf.gradingscale2.features.rubric.components.descriptors

import kotlinx.collections.immutable.ImmutableList

/** A main criterion with subs (rendered with a header row), or a graded-directly main (no header, one leaf). */
internal data class DescriptorCriterionGroup(
    val mainCriterionId: String,
    val mainName: String,
    val shareOfTotal: Double,
    /** False when the main is graded directly: the design shows no header row, only its own leaf. */
    val hasHeader: Boolean,
    val leaves: ImmutableList<DescriptorLeafRow>,
)
