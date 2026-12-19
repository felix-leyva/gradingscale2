package de.felixlf.gradingscale2.entities.features.rubric.wizard

import kotlinx.collections.immutable.ImmutableList

/**
 * Strings-free content of the review summary card (wizard Review and the placeholder overview). [customLevels] is
 * null in one-per-grade mode. A blank [name] is shown as "Name missing".
 */
internal data class ReviewSummary(
    val name: String,
    val subject: String?,
    val scaleName: String,
    val mainCount: Int,
    val leafCount: Int,
    val levelCount: Int,
    val customLevels: ImmutableList<GradeScaleSummary.LevelLabel>?,
) {
    val isNameMissing: Boolean = name.isBlank()
}
