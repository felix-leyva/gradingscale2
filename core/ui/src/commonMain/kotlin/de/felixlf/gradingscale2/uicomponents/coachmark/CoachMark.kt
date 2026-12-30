package de.felixlf.gradingscale2.uicomponents.coachmark

import org.jetbrains.compose.resources.StringResource

/** One help mark: a short sentence beside the element that it explains. */
data class CoachMark(
    val target: CoachMarkTarget,
    val text: StringResource,
)
