package de.felixlf.gradingscale2.entities.models.rubric

import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * A named, reusable grading rubric bound to a grading scale.
 */
@Serializable
data class Rubric(
    val id: String,
    val name: String,
    val subject: String? = null,
    val gradeScaleId: String,
    val levelMode: LevelMode = LevelMode.OnePerGrade,
    @Serializable(with = PersistentListSerializer::class)
    val criteria: PersistentList<Criterion>,
    @Serializable(with = PersistentListSerializer::class)
    val descriptors: PersistentList<Descriptor> = persistentListOf(),
    val isDraft: Boolean = false,
) {
    init {
        if (criteria.isNotEmpty()) {
            val sum = criteria.sumOf { it.weight }
            require(sum == 100) { "Main criterion weights must sum to 100, was $sum" }
        }
    }
}
