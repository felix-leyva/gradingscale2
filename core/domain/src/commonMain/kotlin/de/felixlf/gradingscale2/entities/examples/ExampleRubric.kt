package de.felixlf.gradingscale2.entities.examples

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.CustomLevelValidator
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.Serializable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion as RubricCriterion

// Not in a private companion object: that would hide the generated `serializer()` from the other modules.
private const val FULL_WEIGHT = 100
private const val PERCENT = 100.0

/** One shape for Firebase, the bundled file and the preview. Weights and starts are whole percents, levels best first. */
@Serializable
data class ExampleRubric(
    val order: Int,
    val name: String,
    @Serializable(with = PersistentListSerializer::class)
    val levels: PersistentList<Level>,
    @Serializable(with = PersistentListSerializer::class)
    val criteria: PersistentList<Criterion>,
) {
    @Serializable
    data class Level(val name: String, val start: Int)

    /** [texts] are in the order of the levels. */
    @Serializable
    data class Criterion(
        val name: String,
        val weight: Int,
        @Serializable(with = PersistentListSerializer::class)
        val texts: PersistentList<String>,
    )

    /**
     * The only way to a [Rubric]. None instead of an exception, because the data comes from a server. Criterion and level
     * ids derive from [id], so they are unique across copies.
     */
    fun toRubric(id: String, gradeScaleId: String): Option<Rubric> {
        val customLevels = levels
            .mapIndexed { index, level -> CustomLevel("$id-l${index + 1}", level.name, level.start / PERCENT) }
            .toPersistentList()
        if (!hasValidWeights() || !areValid(customLevels)) return None

        val rubricCriteria = criteria
            .mapIndexed { index, criterion -> RubricCriterion("$id-c${index + 1}", criterion.name, criterion.weight / PERCENT) }
            .toPersistentList()
        return Some(
            Rubric(
                id = id,
                name = name,
                gradeScaleId = gradeScaleId,
                levelMode = LevelMode.Custom(customLevels),
                criteria = rubricCriteria,
                descriptors = descriptorsOf(id, rubricCriteria, customLevels),
            ),
        )
    }

    private fun hasValidWeights(): Boolean =
        criteria.all { it.weight in 0..FULL_WEIGHT } && criteria.sumOf { it.weight } == FULL_WEIGHT

    private fun areValid(customLevels: PersistentList<CustomLevel>): Boolean =
        customLevels.size >= Levels.MIN_CUSTOM_LEVELS &&
            customLevels.indices.all { CustomLevelValidator.validateItem(customLevels, it, persistentListOf()).error == null }

    private fun descriptorsOf(
        rubricId: String,
        rubricCriteria: PersistentList<RubricCriterion>,
        customLevels: PersistentList<CustomLevel>,
    ): PersistentList<Descriptor> = criteria.zip(rubricCriteria)
        .flatMap { (example, criterion) ->
            example.texts.zip(customLevels) { text, level -> Descriptor(rubricId, criterion.id, level.id, text) }
        }
        .toPersistentList()
}
