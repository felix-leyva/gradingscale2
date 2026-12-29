package de.felixlf.gradingscale2.entities.sync

/**
 * A pull changed a rubric that was stored here, with what another device had written. [deviceId] is that device. Only for a
 * screen that is open now: nothing is stored or replayed.
 *
 * It does not say what changed, because an open editor may hold newer typing that wins: only the editor can tell (#122).
 */
data class RubricArrival(
    val rubricId: String,
    val deviceId: String,
)
