package de.felixlf.gradingscale2.entities.models

import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import kotlin.math.ceil

/**
 * The largest percentage with [decimals] that does not reach [threshold]; below 0 if there is none. What a grade covers and the
 * highest percentage of a chosen grade both ask here, so that they cannot differ.
 *
 * The tolerance is far above the noise of a product: `0.29 * 10_000` is just under 2900.
 */
internal fun shownPercentBelow(threshold: Double, decimals: Int): Double {
    val steps = (1..decimals).fold(100) { steps, _ -> steps * 10 }
    return (ceil(threshold * steps - RubricCalculator.THRESHOLD_EPSILON * steps) - 1) / steps
}
