package de.felixlf.gradingscale2.entities.features.rubric.weights

import androidx.compose.runtime.Immutable

/**
 * Precomputed arc slice for the donut chart so Compose Canvas draw phases perform zero
 * per-frame collection allocations. Angles are clockwise degrees from 12 o'clock `[0, 360)`.
 */
@Immutable
internal data class DonutSlice(
    val index: Int,
    val criterionId: String,
    val startAngleDegrees: Float,
    val sweepAngleDegrees: Float,
    val weightPercent: Int,
    val isFocused: Boolean,
    val isLocked: Boolean,
)
