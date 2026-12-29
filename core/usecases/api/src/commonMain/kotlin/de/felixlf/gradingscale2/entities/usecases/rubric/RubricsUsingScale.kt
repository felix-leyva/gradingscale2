package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlinx.collections.immutable.ImmutableList

/**
 * Names of the graded rubrics on a scale, whose evaluations show no results without it.
 *
 * @property withLevelsOfScale One level per grade: only restoring the scale brings the results back.
 * @property withOwnLevels Own levels: choosing another scale brings them back. They keep no copy of the scale, so
 * restoring it works only if another rubric or the app itself knows it.
 */
data class RubricsUsingScale(
    val withLevelsOfScale: ImmutableList<String>,
    val withOwnLevels: ImmutableList<String>,
)
