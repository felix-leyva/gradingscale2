package de.felixlf.gradingscale2.feature.rubric.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Full-screen create flow; carries no arguments because a new wizard always starts empty (drafts open in the editor). */
@Serializable
data object CreateRubricRoute : NavKey
