package de.felixlf.gradingscale2.entities.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.floor

/**
 * Proportional weight scaling, filling after deletion, and making room for new siblings.
 */
internal object WeightScaling {
    fun scaledTo(weights: List<Double>, target: Double): List<Double> {
        require(target.isFinite() && target >= 0.0) {
            "target must be finite and non-negative, got $target"
        }
        requireValidWeights(weights)
        if (weights.isEmpty()) return emptyList()

        val total = weights.sum()
        if (total == 0.0) {
            val equal = normalizeZero(target / weights.size)
            return List(weights.size) { equal }
        }
        if (!total.isFinite()) {
            val maxWeight = weights.max()
            return scaleByTotal(weights.map { it / maxWeight }, target)
        }
        return scaleByTotal(weights, target, total)
    }

    fun fill(weights: List<Double>): List<Double> = scaledTo(weights, WeightMath.TOTAL)

    fun makeRoom(weights: List<Double>): List<Double> {
        val newWeight = WeightMath.TOTAL / (weights.size + 1)
        return scaledTo(weights, WeightMath.TOTAL - newWeight) + newWeight
    }

    @Throws(IllegalArgumentException::class)
    fun toIntegerPercentages(
        weights: List<Double>,
        total: Int = 100,
    ): ImmutableList<Int> {
        require(total >= 0) { "total must be non-negative, got $total" }
        requireValidWeights(weights)
        if (weights.isEmpty()) return persistentListOf()

        val scaled = scaleForIntegerDistribution(weights, total)
        val floored = scaled.map { floor(it).toInt() }
        val remainder = total.toLong() - floored.sumOf { it.toLong() }

        return when {
            remainder > 0L -> distributePositiveRemainder(floored, scaled, remainder)
            remainder < 0L -> distributeNegativeRemainder(floored, scaled, -remainder)
            else -> floored.toImmutableList()
        }
    }

    @Throws(IllegalArgumentException::class)
    private fun scaleForIntegerDistribution(
        weights: List<Double>,
        total: Int,
    ): List<Double> {
        val maxScaledPerItem = Int.MAX_VALUE.toDouble() / weights.size
        return weights.map { weight ->
            val value = weight * total
            require(value <= maxScaledPerItem) {
                "scaled weight ($value) exceeds integer capacity"
            }
            value
        }
    }

    private fun distributePositiveRemainder(
        floored: List<Int>,
        scaled: List<Double>,
        remainder: Long,
    ): ImmutableList<Int> {
        val fullRounds = (remainder / scaled.size).toInt()
        val extraCount = (remainder % scaled.size).toInt()
        val boostedIndices = when (extraCount) {
            0 -> emptySet()
            else ->
                scaled.indices
                    .sortedByDescending { index -> scaled[index] - floor(scaled[index]) }
                    .take(extraCount)
                    .toSet()
        }
        return floored.mapIndexed { index, value ->
            value + fullRounds + if (index in boostedIndices) 1 else 0
        }.toImmutableList()
    }

    private fun distributeNegativeRemainder(
        floored: List<Int>,
        scaled: List<Double>,
        initialDeficit: Long,
    ): ImmutableList<Int> {
        val rankedAsc = scaled.indices.sortedBy { index -> scaled[index] - floor(scaled[index]) }
        return decrementDeficit(floored, rankedAsc, initialDeficit).toImmutableList()
    }

    private tailrec fun decrementDeficit(
        values: List<Int>,
        rankedAsc: List<Int>,
        deficit: Long,
    ): List<Int> {
        if (deficit <= 0L) return values
        val positiveIndices = rankedAsc.filter { values[it] > 0 }
        val minPositive = positiveIndices.minOf { values[it] }.toLong()
        val fullRounds = minOf(minPositive, deficit / positiveIndices.size)
        if (fullRounds == 0L) {
            val decrementedIndices = positiveIndices.take(deficit.toInt()).toSet()
            return values.mapIndexed { index, value ->
                if (index in decrementedIndices) value - 1 else value
            }
        }
        val positiveSet = positiveIndices.toSet()
        val decrement = fullRounds.toInt()
        val updated = values.mapIndexed { index, value ->
            if (index in positiveSet) value - decrement else value
        }
        return decrementDeficit(updated, rankedAsc, deficit - fullRounds * positiveIndices.size)
    }

    fun requireValidWeights(weights: List<Double>) {
        for (w in weights) {
            require(w.isFinite() && w >= 0.0) { "weights must be finite and non-negative" }
        }
    }

    fun normalizeZero(value: Double): Double = if (value == 0.0) 0.0 else value

    private fun scaleByTotal(
        weights: List<Double>,
        target: Double,
        total: Double = weights.sum(),
    ): List<Double> = weights.map { w -> normalizeZero((w / total) * target) }
}
