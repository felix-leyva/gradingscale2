package de.felixlf.gradingscale2.features.rubric.components.levels

import kotlinx.collections.immutable.ImmutableList

/** One grade of the scale, mapped to the custom levels whose whole-percent ranges overlap it (desktop preview). */
internal data class GradePreviewRow(
    val gradeName: String,
    val startPercent: Int,
    val endPercent: Int,
    /** Best first; empty in one-per-grade mode ([isOwnLevel]). */
    val levelNames: ImmutableList<String>,
    /** Ramp colour of the first (best) hit; null when nothing covers the grade or in one-per-grade mode. */
    val firstRampIndex: Int?,
    /** One-per-grade: the grade is its own level ("Own level · 1"). */
    val isOwnLevel: Boolean,
) {
    val isSplit: Boolean = levelNames.size > 1
    val isUncovered: Boolean = !isOwnLevel && levelNames.isEmpty()
}
