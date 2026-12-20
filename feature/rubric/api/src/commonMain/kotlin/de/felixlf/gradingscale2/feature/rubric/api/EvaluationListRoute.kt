package de.felixlf.gradingscale2.feature.rubric.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Evaluations of one rubric (#21); "Use for evaluation" in the editor opens it. */
@Serializable
data class EvaluationListRoute(
    val rubricId: String,
) : NavKey
