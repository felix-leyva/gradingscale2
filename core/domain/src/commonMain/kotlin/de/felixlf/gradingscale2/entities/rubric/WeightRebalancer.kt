package de.felixlf.gradingscale2.entities.rubric

import kotlin.math.abs

/**
 * Lock-aware rebalancing, even distribution, and bounds queries for sibling weights.
 */
internal object WeightRebalancer {
    fun rebalance(
        weights: List<Double>,
        locks: List<Boolean>,
        index: Int,
        value: Double,
    ): List<Double> {
        requireValidLocksAndIndex(weights, locks, index)
        require(value.isFinite()) { "value must be finite, got $value" }

        if (locks[index]) {
            return scaleUnlockedToRemainder(weights, locks, useZeroWeights = false)
        }

        val lockedOthers = lockedSum(weights, locks, excludedIndex = index)
        require(lockedOthers - WeightMath.TOTAL <= WeightMath.EPSILON) {
            "locked weights sum ($lockedOthers) exceeds ${WeightMath.TOTAL}"
        }

        val available = (WeightMath.TOTAL - lockedOthers).coerceAtLeast(0.0)
        val freeIndices = weights.indices.filter { i -> i != index && !locks[i] }
        if (freeIndices.isEmpty()) {
            val out = weights.toMutableList()
            out[index] = available
            return out
        }

        val clamped = WeightScaling.normalizeZero(value.coerceIn(0.0, available))
        val rest = WeightScaling.scaledTo(freeIndices.map { weights[it] }, available - clamped)
        val out = applyAtIndices(weights, freeIndices, rest).toMutableList()
        out[index] = clamped
        return out
    }

    fun splitEvenly(
        weights: List<Double>,
        locks: List<Boolean>,
    ): List<Double> {
        require(locks.size == weights.size) {
            "locks size (${locks.size}) must match weights size (${weights.size})"
        }
        WeightScaling.requireValidWeights(weights)
        return scaleUnlockedToRemainder(weights, locks, useZeroWeights = true)
    }

    private fun scaleUnlockedToRemainder(
        weights: List<Double>,
        locks: List<Boolean>,
        useZeroWeights: Boolean,
    ): List<Double> {
        val lockedTotal = lockedSum(weights, locks)
        val freeIndices = weights.indices.filter { !locks[it] }
        if (freeIndices.isEmpty()) {
            if (weights.isNotEmpty()) {
                require(abs(lockedTotal - WeightMath.TOTAL) <= WeightMath.EPSILON) {
                    "locked weights sum ($lockedTotal) must equal ${WeightMath.TOTAL} when all weights are locked"
                }
            }
            return weights.toList()
        }
        require(lockedTotal - WeightMath.TOTAL <= WeightMath.EPSILON) {
            "locked weights sum ($lockedTotal) exceeds ${WeightMath.TOTAL}"
        }
        val remaining = (WeightMath.TOTAL - lockedTotal).coerceAtLeast(0.0)
        val source = if (useZeroWeights) {
            List(freeIndices.size) { 0.0 }
        } else {
            freeIndices.map { weights[it] }
        }
        val rest = WeightScaling.scaledTo(source, remaining)
        return applyAtIndices(weights, freeIndices, rest)
    }

    fun maxFor(
        weights: List<Double>,
        locks: List<Boolean>,
        index: Int,
    ): Double {
        requireValidLocksAndIndex(weights, locks, index)
        val lockedOthers = lockedSum(weights, locks, excludedIndex = index)
        return (WeightMath.TOTAL - lockedOthers).coerceAtLeast(0.0)
    }

    fun canChange(locks: List<Boolean>, index: Int): Boolean {
        require(index in locks.indices) { "index $index out of bounds for size ${locks.size}" }
        if (locks[index]) return false
        for (i in locks.indices) {
            if (i != index && !locks[i]) return true
        }
        return false
    }

    private fun requireValidLocksAndIndex(
        weights: List<Double>,
        locks: List<Boolean>,
        index: Int,
    ) {
        require(locks.size == weights.size) {
            "locks size (${locks.size}) must match weights size (${weights.size})"
        }
        require(index in weights.indices) { "index $index out of bounds for size ${weights.size}" }
        WeightScaling.requireValidWeights(weights)
    }

    private fun lockedSum(
        weights: List<Double>,
        locks: List<Boolean>,
        excludedIndex: Int = -1,
    ): Double {
        var sum = 0.0
        for (i in weights.indices) {
            if (i != excludedIndex && locks[i]) {
                sum += weights[i]
            }
        }
        return sum
    }

    private fun applyAtIndices(
        weights: List<Double>,
        indices: List<Int>,
        values: List<Double>,
    ): List<Double> {
        val out = weights.toMutableList()
        for (k in indices.indices) {
            out[indices[k]] = values[k]
        }
        return out
    }
}
