package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute

/**
 * True for the screens with a coloured title, where every field can be changed: the bar or rail of the parts takes the
 * same colour there. A class in the pane of a wide window is not on its own route, so there only its title is coloured.
 */
internal fun isEditing(route: NavKey): Boolean = when (route) {
    CreateRubricRoute, is EditRubricRoute, is ClassRoute -> true
    else -> false
}
