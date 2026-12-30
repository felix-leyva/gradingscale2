package de.felixlf.gradingscale2.entities.features.sharing

internal data class SharingRulesUIState(
    /** An earlier version was accepted: the step says that the rules changed. */
    val hasChanged: Boolean = false,
    val isAccepting: Boolean = false,
    /** The acceptance could not be stored. */
    val hasFailed: Boolean = false,
)
