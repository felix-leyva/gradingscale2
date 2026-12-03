package de.felixlf.gradingscale2.entities.models.rubric

import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * A criterion (or sub-criterion) in a grading rubric.
 * Max nesting depth is 2 levels: main criterion -> sub-criterion.
 */
@Serializable
data class Criterion(
    val id: String,
    val name: String,
    val weight: Int,
    @Serializable(with = PersistentListSerializer::class)
    val subCriteria: PersistentList<Criterion> = persistentListOf(),
) {
    init {
        require(weight in 0..100) { "Criterion weight must be in 0..100, was $weight" }
        require(subCriteria.all { it.subCriteria.isEmpty() }) {
            "Criterion nesting depth cannot exceed 2 (sub-criteria cannot have sub-criteria)"
        }
        if (subCriteria.isNotEmpty()) {
            val sum = subCriteria.sumOf { it.weight }
            require(sum == 100) { "Sub-criterion weights must sum to 100, was $sum" }
        }
    }

    val isLeaf: Boolean
        get() = subCriteria.isEmpty()
}
