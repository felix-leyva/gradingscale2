package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** The shared rubric under new ids, with its criteria, levels and descriptors still pointing at each other. */
internal object SharedRubricCopy {
    /** [target] has the same grades as [shared] in the same best-first order ([SharedScaleMatch] or a copy of it). */
    fun of(rubric: Rubric, shared: GradeScale, target: GradeScale, newId: () -> String): Rubric {
        val id = newId()
        val criterionIds = rubric.allCriteria.associate { it.id to newId() }
        val oldLevels = (rubric.levelMode as? LevelMode.Custom)?.levels
        val newLevels = oldLevels?.map { it.copy(id = newId()) }?.toPersistentList()
        val levelKeys = if (oldLevels != null && newLevels != null) {
            oldLevels.map { it.id }.zip(newLevels.map { it.id }).toMap()
        } else {
            shared.sortedGrades.map { it.uuid }.zip(target.sortedGrades.map { it.uuid }).toMap()
        }
        val descriptors = rubric.descriptors
            .filter { it.criterionId in rubric.leafCriterionIds && it.levelKey in levelKeys }
            .map {
                it.copy(
                    rubricId = id,
                    criterionId = criterionIds.getValue(it.criterionId),
                    levelKey = levelKeys.getValue(it.levelKey),
                )
            }
        return Rubric(
            id = id,
            name = rubric.name,
            subject = rubric.subject,
            gradeScaleId = target.id,
            levelMode = newLevels?.let { LevelMode.Custom(it) } ?: LevelMode.OnePerGrade,
            criteria = rubric.criteria.map { it.renumbered(criterionIds) }.toPersistentList(),
            descriptors = descriptors.toPersistentList(),
            isDraft = false,
            deletedScaleLevels = persistentListOf(),
        )
    }

    private fun Criterion.renumbered(ids: Map<String, String>): Criterion = copy(
        id = ids.getValue(id),
        subCriteria = subCriteria.map { it.renumbered(ids) }.toPersistentList(),
    )
}
