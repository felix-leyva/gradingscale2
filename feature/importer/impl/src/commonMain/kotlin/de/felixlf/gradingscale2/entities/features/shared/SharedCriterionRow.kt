package de.felixlf.gradingscale2.entities.features.shared

/** [weight] is the share within the parent, 0 to 1. */
internal data class SharedCriterionRow(val id: String, val name: String, val weight: Double, val isSub: Boolean)
