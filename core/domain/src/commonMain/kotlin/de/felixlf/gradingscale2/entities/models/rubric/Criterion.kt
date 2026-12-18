package de.felixlf.gradingscale2.entities.models.rubric

import de.felixlf.gradingscale2.entities.rubric.WeightMath
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * A criterion (or sub-criterion) in a grading rubric. Max nesting depth is 2 levels: main criterion -> sub-criterion.
 *
 * [weight] is this criterion's share of its parent (or of the rubric, for a main criterion) as a `0.0..1.0` fraction,
 * the same unit as [WeightMath], so splits such as thirds need no rounding. Percent formatting belongs to the UI.
 * Individual weights keep exact bounds (rebalancing already clamps them); only sums are epsilon-tolerant.
 */
@Serializable
data class Criterion(
    val id: String,
    val name: String,
    val weight: Double,
    @Serializable(with = PersistentListSerializer::class)
    val subCriteria: PersistentList<Criterion> = persistentListOf(),
) {
    init {
        // The range check alone also rejects NaN and ±∞ (every comparison with NaN is false).
        require(weight in 0.0..1.0) { "Criterion weight must be in 0.0..1.0, was $weight" }
        require(subCriteria.all { it.subCriteria.isEmpty() }) {
            "Criterion nesting depth cannot exceed 2 (sub-criteria cannot have sub-criteria)"
        }
        if (subCriteria.isNotEmpty()) {
            val weights = subCriteria.map { it.weight }
            require(WeightMath.sumsToTotal(weights)) { "Sub-criterion weights must sum to 1.0, was ${weights.sum()}" }
        }
    }

    val isLeaf: Boolean
        get() = subCriteria.isEmpty()
}
