package de.felixlf.gradingscale2.uicomponents.coachmark

/** A mark with its place in the row; [step] counts from 0. */
internal data class ShownCoachMark(
    val mark: CoachMark,
    val step: Int,
    val stepCount: Int,
)
