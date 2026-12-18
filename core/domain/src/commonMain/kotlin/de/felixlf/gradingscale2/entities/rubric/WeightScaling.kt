package de.felixlf.gradingscale2.entities.rubric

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
