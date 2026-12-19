package de.felixlf.gradingscale2.entities.features.rubric.weights

import androidx.compose.runtime.Immutable

/**
 * Draggable boundary handle rendered only when both adjacent siblings are unlocked,
 * preventing locked slices from moving across ring boundaries.
 */
@Immutable
internal data class DonutHandle(
    val leftIndex: Int,
    val rightIndex: Int,
    val angleDegrees: Float,
)
