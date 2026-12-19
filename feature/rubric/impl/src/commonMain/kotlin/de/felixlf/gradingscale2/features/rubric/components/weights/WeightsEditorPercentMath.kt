package de.felixlf.gradingscale2.features.rubric.components.weights

import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure integer-percentage conversion and validation helpers wrapping `WeightMath` `0.0..1.0` fractions.
 */
internal object WeightsEditorPercentMath {
    /** Debounce window before a pending number-field edit automatically applies or reverts. */
    const val FIELD_DEBOUNCE_MILLIS: Long = 1_500L

    private const val PERCENT_SCALE = 100.0
    private const val MAX_PERCENT = 100
    private val WHOLE_NUMBER_REGEX = Regex("^\\d{1,3}$")

    /** Rounds a `0.0..1.0` fraction to its displayed whole percent (`0..100`). */
    fun fractionToWholePercent(weight: Double): Int =
        (weight * PERCENT_SCALE).roundToInt().coerceIn(0, MAX_PERCENT)

    /** Converts a validated whole percent (`0..100`) to a `0.0..1.0` fraction. */
    fun wholePercentToFraction(percent: Int): Double =
        percent.coerceIn(0, MAX_PERCENT) / PERCENT_SCALE

    /** Epsilon-guarded floor of `WeightMath.maxFor * 100` so `1.0 - 0.29` yields `71`, not `70`. */
    fun maxPercentFor(
        weights: ImmutableList<Double>,
        locks: ImmutableList<Boolean>,
        index: Int,
    ): Int {
        val rawMax = WeightMath.maxFor(weights, locks, index) * PERCENT_SCALE
        return floor(rawMax + WeightMath.EPSILON * PERCENT_SCALE).toInt().coerceIn(0, MAX_PERCENT)
    }

    /**
     * Complement of [maxPercentFor] (`100 - maxPercent`) so `"Max. X % · Y % is locked"` always sums to 100.
     * When one `1/3` item is locked, its row displays `33 %`, while `maxPercentFor` floors `66.666…` to `66`
     * and `lockedPercentFor(66)` returns `34`, keeping `max + locked == 100`.
     */
    fun lockedPercentFor(maxPercent: Int): Int =
        (MAX_PERCENT - maxPercent).coerceIn(0, MAX_PERCENT)

    /**
     * Trims input and matches `^\d{1,3}$` (rejecting blanks, signs, fractions, non-digits, and `>= 1000`
     * / overflow). Values in `0..maxPercent` are valid; values above `maxPercent` return
     * [WeightsEditorFieldError.MaxExceeded] when [lockedPercent] > 0, else [WeightsEditorFieldError.Max100Exceeded].
     */
    fun validateWholePercentInput(
        rawText: String,
        maxPercent: Int,
        lockedPercent: Int,
    ): WeightsEditorFieldValidation {
        val trimmed = rawText.trim()
        if (!WHOLE_NUMBER_REGEX.matches(trimmed)) {
            return WeightsEditorFieldValidation.Invalid(WeightsEditorFieldError.InvalidWholeNumber(maxPercent))
        }
        val parsed = trimmed.toInt()
        return when {
            parsed <= maxPercent -> WeightsEditorFieldValidation.Valid(parsed)
            lockedPercent > 0 -> WeightsEditorFieldValidation.Invalid(
                WeightsEditorFieldError.MaxExceeded(maxPercent = maxPercent, lockedPercent = lockedPercent),
            )
            else -> WeightsEditorFieldValidation.Invalid(WeightsEditorFieldError.Max100Exceeded)
        }
    }

    /**
     * Rebalances only [leftIndex] and [rightIndex] via `WeightMath.rebalance`, leaving all other weights
     * bit-identical. Returns [weights] untouched when the pair sum is non-positive or either neighbour is locked.
     */
    fun rebalancePair(
        weights: ImmutableList<Double>,
        locks: ImmutableList<Boolean>,
        leftIndex: Int,
        rightIndex: Int,
        leftWeight: Double,
    ): ImmutableList<Double> {
        if (leftIndex !in weights.indices || rightIndex !in weights.indices || leftIndex == rightIndex) {
            return weights
        }
        if (locks[leftIndex] || locks[rightIndex]) return weights
        val pairSum = weights[leftIndex] + weights[rightIndex]
        if (pairSum <= 0.0) return weights
        val pairOnlyLocks = weights.indices.map { index -> index != leftIndex && index != rightIndex }
        val clampedLeft = leftWeight.coerceIn(0.0, pairSum)
        return WeightMath.rebalance(weights, pairOnlyLocks, leftIndex, clampedLeft).toImmutableList()
    }
}
