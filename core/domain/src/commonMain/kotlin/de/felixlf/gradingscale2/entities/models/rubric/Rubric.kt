package de.felixlf.gradingscale2.entities.models.rubric

import de.felixlf.gradingscale2.entities.rubric.WeightMath
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * A named, reusable grading rubric bound to a grading scale. Main criterion weights are `0.0..1.0` fractions that
 * must sum to `1.0` within [WeightMath.EPSILON], so even splits such as thirds are accepted.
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
    /**
     * Only for [LevelMode.OnePerGrade]: the levels of the deleted scale, because grades exist only in their scale and
     * descriptors need their order. Ids are the grade ids, starts the exact thresholds, or whole percents with the lowest at
     * 0 if a version before #328 wrote them (Levels.fromCopy, DeletedScaleRestore). Empty while the scale exists and as soon as another one is chosen.
     */
    @Serializable(with = PersistentListSerializer::class)
    val deletedScaleLevels: PersistentList<CustomLevel> = persistentListOf(),
) {
    init {
        if (criteria.isNotEmpty()) {
            val weights = criteria.map { it.weight }
            require(WeightMath.sumsToTotal(weights)) { "Main criterion weights must sum to 1.0, was ${weights.sum()}" }
        }
    }

    /**
     * Every main criterion followed by its sub-criteria, in rubric order. Kept as a list (not a set) so
     * persistence layers can still detect duplicate IDs before they hit storage constraints.
     */
    @Transient
    val allCriteria: ImmutableList<Criterion> =
        criteria.flatMap { main -> listOf(main) + main.subCriteria }.toImmutableList()

    /** IDs of [allCriteria]; used to scope cascades (descriptors, grades) to this rubric. */
    @Transient
    val allCriterionIds: ImmutableSet<String> = allCriteria.map { it.id }.toImmutableSet()

    /**
     * IDs of the criteria that can actually be graded: a main criterion without subs, otherwise its subs.
     * Grades and descriptors are only valid on these.
     */
    @Transient
    val leafCriterionIds: ImmutableSet<String> =
        criteria.leaves().map { it.id }.toImmutableSet()
}
