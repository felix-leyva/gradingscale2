package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.runtime.Immutable

/**
 * A draggable circular boundary separating adjacent unlocked siblings [leftIndex] and [rightIndex]
 * (`rightIndex == leftIndex + 1`, strictly `0 until size - 1` — no 12 o'clock wrap-around handle).
 * [boundaryFraction] is in `0.0..<1.0` clockwise from 12 o'clock (`-90°`), anchored at slice `0`.
 */
@Immutable
internal data class WeightsDonutHandle(
    val leftIndex: Int,
    val rightIndex: Int,
    val boundaryFraction: Double,
)
