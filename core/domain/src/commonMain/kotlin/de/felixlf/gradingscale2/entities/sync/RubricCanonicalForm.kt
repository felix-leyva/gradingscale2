package de.felixlf.gradingscale2.entities.sync

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/**
 * The one form of a rubric that is written, hashed and read, so that two devices with the same rubric agree. It matches
 * what the DAOs store: descriptors of leaf criteria only, one per (criterion, level) with the last one winning, and no
 * deleted-scale levels beside custom ones.
 */
internal fun Rubric.canonicalForSync(): Rubric = copy(
    descriptors = descriptors
        .filter { it.criterionId in leafCriterionIds }
        .associateBy { DescriptorCellKey(it.criterionId, it.levelKey) }
        .values
        .map { it.copy(rubricId = id) }
        .sortedWith(compareBy({ it.criterionId }, { it.levelKey }))
        .toPersistentList(),
    deletedScaleLevels = keptDeletedScaleLevels(),
)

private fun Rubric.keptDeletedScaleLevels(): PersistentList<CustomLevel> =
    when (levelMode) {
        LevelMode.OnePerGrade -> deletedScaleLevels
        is LevelMode.Custom -> persistentListOf()
    }
