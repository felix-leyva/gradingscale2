package de.felixlf.gradingscale2.entities.features.sharing

internal sealed interface SharingRulesEvent {
    /** The acceptance is stored: what waited for it may happen. */
    data object Accepted : SharingRulesEvent
}
