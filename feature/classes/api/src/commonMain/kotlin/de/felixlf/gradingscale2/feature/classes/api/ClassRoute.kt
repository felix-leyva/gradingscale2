package de.felixlf.gradingscale2.feature.classes.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Phone: one class, pushed from the list. The desktop shows classes in a pane instead, so it rarely sees this key. */
@Serializable
data class ClassRoute(
    val classId: String,
) : NavKey
