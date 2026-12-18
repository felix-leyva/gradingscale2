package de.felixlf.gradingscale2.entities.rubric

import kotlin.math.abs

/**
 * Pure floating-point math functions for keeping sibling criterion weights in `0.0..1.0`
 * summing to [TOTAL] (`1.0`, within [EPSILON]).
 */
object WeightMath {
    const val TOTAL: Double = 1.0
    const val EPSILON: Double = 1e-9

    /**
     * Whether [weights] sum to [TOTAL] within [EPSILON]. This is the single tolerance rule for every
     * weight-sum invariant, so 1/3 + 1/3 + 1/3 (and any rebalanced split) passes, while a genuinely
     * incomplete split such as 0.3 + 0.3 + 0.3 does not. An empty list sums to `0.0` and is rejected.
     */
    fun sumsToTotal(weights: Iterable<Double>): Boolean = abs(weights.sum() - TOTAL) <= EPSILON

    /**
     * Scales [weights] proportionally so they sum to [target].
     * When all weights are `0.0`, splits [target] evenly across all elements.
     */
    fun scaledTo(weights: List<Double>, target: Double): List<Double> =
        WeightScaling.scaledTo(weights, target)

    /**
     * Scales remaining sibling [weights] back to [TOTAL] (`1.0`) after deleting an item.
     */
    fun fill(weights: List<Double>): List<Double> =
        WeightScaling.fill(weights)

    /**
     * Makes room for a newly added sibling weight: the new item receives `1.0 / (n + 1)`,
     * and existing [weights] are scaled proportionally to the remainder.
     */
    fun makeRoom(weights: List<Double>): List<Double> =
        WeightScaling.makeRoom(weights)

    /**
     * Sets an unlocked weight at [index] to [value] (clamped to `0.0..maxFor`) and shares the
     * remainder proportionally among unlocked siblings. Locked weights never change. When
     * [index] is locked, scales any unlocked siblings to `TOTAL - sum(locked)`. When [index] is
     * the sole unlocked weight, forces it to `maxFor` so the total reaches [TOTAL].
     */
    fun rebalance(
        weights: List<Double>,
        locks: List<Boolean>,
        index: Int,
        value: Double,
    ): List<Double> = WeightRebalancer.rebalance(weights, locks, index, value)

    /**
     * Distributes `1.0 - sum(locked)` equally across all unlocked items,
     * leaving locked weights unchanged.
     */
    fun splitEvenly(
        weights: List<Double>,
        locks: List<Boolean> = List(weights.size) { false },
    ): List<Double> = WeightRebalancer.splitEvenly(weights, locks)

    /**
     * Maximum weight assignable to [index] given the locked weights of its siblings
     * (`(1.0 - sum(lockedOthers)).coerceAtLeast(0.0)`).
     */
    fun maxFor(
        weights: List<Double>,
        locks: List<Boolean>,
        index: Int,
    ): Double = WeightRebalancer.maxFor(weights, locks, index)

    /**
     * Whether the weight at [index] can be changed (false if locked itself or all others are locked).
     */
    fun canChange(locks: List<Boolean>, index: Int): Boolean =
        WeightRebalancer.canChange(locks, index)
}
