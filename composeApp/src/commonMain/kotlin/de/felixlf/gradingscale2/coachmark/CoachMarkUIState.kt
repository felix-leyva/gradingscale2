package de.felixlf.gradingscale2.coachmark

/** [active] is null while nothing is explained, also before it is known what was seen: marks must not appear and vanish. */
internal data class CoachMarkUIState(
    val active: ActiveCoachMark? = null,
)
