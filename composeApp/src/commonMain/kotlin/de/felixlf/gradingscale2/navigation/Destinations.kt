package de.felixlf.gradingscale2.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Grading
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_classes
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_grade_importerr
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_grade_scale_detail
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_grade_scale_list
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_rubrics
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_weighted_grade_calculator
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource

/** The main tabs in bar and rail order. The order is free to change: [DestinationsSerializer] does not depend on it. */
@Serializable(with = DestinationsSerializer::class)
enum class Destinations(
    val label: StringResource,
    val icon: ImageVector,
) : NavKey {
    GradeScaleList(Res.string.destinations_menu_grade_scale_list, Icons.AutoMirrored.Filled.ListAlt),

    GradeScaleCalculator(Res.string.destinations_menu_grade_scale_detail, Icons.Default.Calculate),

    WeightedGradeCalculator(Res.string.destinations_menu_weighted_grade_calculator, Icons.AutoMirrored.Filled.Grading),

    Rubrics(Res.string.destinations_menu_rubrics, Icons.Default.Checklist),

    Classes(Res.string.destinations_menu_classes, Icons.Default.Groups),

    GradeImporter(Res.string.destinations_menu_grade_importerr, Icons.Default.Download),
}
