package de.felixlf.gradingscale2.feature.rubric.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** One evaluation: details and student list (#21). */
@Serializable
data class EvaluationRoute(
    val evaluationId: String,
) : NavKey
