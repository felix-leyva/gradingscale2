package de.felixlf.gradingscale2.feature.rubric.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Editor destination (#20): one stored rubric, edited in place. */
@Serializable
data class EditRubricRoute(
    val rubricId: String,
) : NavKey
