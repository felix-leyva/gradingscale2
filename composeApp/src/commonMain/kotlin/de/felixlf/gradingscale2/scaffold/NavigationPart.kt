package de.felixlf.gradingscale2.scaffold

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Groups
import androidx.compose.ui.graphics.vector.ImageVector
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_classes
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_evaluations
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_rubrics
import org.jetbrains.compose.resources.StringResource

/**
 * The parts of "Rubrics & Classes" as the second bar and the rail show them, in their order. Only how a part looks:
 * which screens belong to it is not decided here.
 */
internal enum class NavigationPart(
    val label: StringResource,
    val icon: ImageVector,
) {
    Evaluations(Res.string.destinations_menu_evaluations, Icons.AutoMirrored.Filled.FactCheck),
    Rubrics(Res.string.destinations_menu_rubrics, Icons.Default.Checklist),
    Classes(Res.string.destinations_menu_classes, Icons.Default.Groups),
}
