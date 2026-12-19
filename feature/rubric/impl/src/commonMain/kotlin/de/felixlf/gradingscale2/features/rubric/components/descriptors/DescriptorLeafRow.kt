package de.felixlf.gradingscale2.features.rubric.components.descriptors

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** A gradeable row; only [texts] varies per keystroke, the counts are derived once as stored vals. */
internal data class DescriptorLeafRow(
    val criterionId: String,
    val name: String,
    /** "Grammar › Accents" for subs, the own name when graded directly. */
    val path: String,
    /** Drives the design's indent: subs sit under a group header, graded-directly mains do not. */
    val isSubCriterion: Boolean,
    /** Normalised share, so mid-edit trees still sum to 1 (GradeShareCalculator). */
    val shareOfTotal: Double,
    /** Aligned with the model's columns; "" when the cell has no non-blank descriptor. */
    val texts: ImmutableList<String>,
) {
    val isNameMissing: Boolean = name.isBlank()
    val levelWritten: ImmutableList<Boolean> = texts.map { it.isNotBlank() }.toImmutableList()
    val writtenCount: Int = levelWritten.count { it }
    val levelCount: Int = texts.size

    /** Zero levels counts as complete: nothing to write, so nothing is shown in amber. */
    val isComplete: Boolean = writtenCount == levelCount
}
