package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList

/** Scales and the remembered selection arrive together, so the first state never flashes the wrong scale. */
internal data class GradeScaleSource(
    val scales: ImmutableList<GradeScale>,
    val lastSelectedId: String?,
)
