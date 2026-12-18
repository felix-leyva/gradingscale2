package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * Serializable snapshot of all rubric-related entities persisted in KStore for web targets.
 */
@Serializable
internal data class RubricStoreData(
    @Serializable(with = PersistentListSerializer::class)
    val rubrics: PersistentList<Rubric> = persistentListOf(),
    @Serializable(with = PersistentListSerializer::class)
    val evaluations: PersistentList<Evaluation> = persistentListOf(),
    @Serializable(with = PersistentListSerializer::class)
    val criterionGrades: PersistentList<CriterionGrade> = persistentListOf(),
)
