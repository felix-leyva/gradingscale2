package de.felixlf.gradingscale2.entities.models

import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import kotlin.math.ceil

/** One more, and a step would be as small as the tolerance with which a threshold counts as reached. */
private const val FINEST_DECIMALS = 6

/**
 * The largest percentages that do not reach [threshold], first with [decimals], then with more for a grade that is narrower than
 * such a step; below 0 if there is none. What a grade covers and the highest percentage of a chosen grade both take the first
 * one that still gets the grade, so that they cannot differ.
 */
internal fun shownPercentsBelow(threshold: Double, decimals: Int): Sequence<Double> =
    (decimals..FINEST_DECIMALS).asSequence().map { shownPercentBelow(threshold, it) }

/** The tolerance is far above the noise of a product: `0.29 * 10_000` is just under 2900. */
private fun shownPercentBelow(threshold: Double, decimals: Int): Double {
    val steps = (1..decimals).fold(100) { steps, _ -> steps * 10 }
    return (ceil(threshold * steps - RubricCalculator.THRESHOLD_EPSILON * steps) - 1) / steps
}
