package de.felixlf.gradingscale2.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Groups
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_classes
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_evaluations
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_rubrics
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource

/**
 * The three parts of [Destinations.RubricsAndClasses] in bar order; which screens belong to one says [partOf]. Saved by
 * name. A part is also the key of its own list, the screen below everything else in it.
 */
@Serializable
internal enum class RubricPart(
    val label: StringResource,
    val icon: ImageVector,
) : NavKey {
    Evaluations(Res.string.destinations_menu_evaluations, Icons.AutoMirrored.Filled.FactCheck),
    Rubrics(Res.string.destinations_menu_rubrics, Icons.Default.Checklist),
    Classes(Res.string.destinations_menu_classes, Icons.Default.Groups),
}
