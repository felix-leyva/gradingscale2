package de.felixlf.gradingscale2.feature.rubric.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Editor destination (#20 fills it; until then a read-only overview proves the stored rubric round-trips). */
@Serializable
data class EditRubricRoute(
    val rubricId: String,
) : NavKey
