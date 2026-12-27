package de.felixlf.gradingscale2.entities.features.shared

import kotlinx.collections.immutable.ImmutableList

internal data class SharedDescriptorGroup(
    val criterionId: String,
    val criterionName: String,
    val texts: ImmutableList<SharedDescriptorText>,
)
