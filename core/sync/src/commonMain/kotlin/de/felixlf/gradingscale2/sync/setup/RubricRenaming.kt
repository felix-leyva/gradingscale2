package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

/** The rubric under other ids, with criteria, levels and descriptors still pointing at each other. An id without a new one stays. */
internal fun Rubric.renamed(id: String, criterionIds: Map<String, String>, levelKeys: Map<String, String>): Rubric = copy(
    id = id,
    levelMode = when (val mode = levelMode) {
        LevelMode.OnePerGrade -> mode
        is LevelMode.Custom -> LevelMode.Custom(mode.levels.renamed(levelKeys))
    },
    criteria = criteria.map { it.renamed(criterionIds) }.toPersistentList(),
    descriptors = descriptors.map {
        it.copy(
            rubricId = id,
            criterionId = criterionIds[it.criterionId] ?: it.criterionId,
            levelKey = levelKeys[it.levelKey] ?: it.levelKey,
        )
    }.toPersistentList(),
    deletedScaleLevels = deletedScaleLevels.renamed(levelKeys),
)

/** The custom levels, or those of the deleted scale: what a level key can name besides a grade. */
internal val Rubric.ownLevels: List<CustomLevel>
    get() = when (val mode = levelMode) {
        LevelMode.OnePerGrade -> deletedScaleLevels
        is LevelMode.Custom -> mode.levels
    }

private fun PersistentList<CustomLevel>.renamed(ids: Map<String, String>): PersistentList<CustomLevel> =
    map { it.copy(id = ids[it.id] ?: it.id) }.toPersistentList()

private fun Criterion.renamed(ids: Map<String, String>): Criterion =
    copy(id = ids[id] ?: id, subCriteria = subCriteria.map { it.renamed(ids) }.toPersistentList())
