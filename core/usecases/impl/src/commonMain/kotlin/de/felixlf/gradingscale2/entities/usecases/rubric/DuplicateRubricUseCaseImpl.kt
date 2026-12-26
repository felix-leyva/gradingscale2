package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.collections.immutable.toPersistentList

internal class DuplicateRubricUseCaseImpl(
    private val rubricRepository: RubricRepository,
    private val idGenerator: RubricIdGenerator,
) : DuplicateRubricUseCase {
    override suspend operator fun invoke(
        rubricId: String,
        newName: String?,
    ): Option<Rubric> = option {
        val source = ensureNotNull(ReadCap.firstOf(rubricRepository.getRubricById(rubricId)))
        val duplicatedRubricId = idGenerator()

        val criterionIdMap = source.allCriterionIds.associateWith { idGenerator() }

        val customLevelIdMap = when (val mode = source.levelMode) {
            LevelMode.OnePerGrade -> emptyMap()
            is LevelMode.Custom -> mode.levels.map { it.id }.associateWith { idGenerator() }
        }

        val duplicatedCriteria = source.criteria.map { main ->
            val duplicatedSubs = main.subCriteria.map { sub ->
                sub.copy(id = criterionIdMap.getValue(sub.id))
            }.toPersistentList()
            main.copy(
                id = criterionIdMap.getValue(main.id),
                subCriteria = duplicatedSubs,
            )
        }.toPersistentList()

        val duplicatedLevelMode = when (val mode = source.levelMode) {
            LevelMode.OnePerGrade -> LevelMode.OnePerGrade
            is LevelMode.Custom -> LevelMode.Custom(
                levels = mode.levels.map { level ->
                    level.copy(id = customLevelIdMap.getValue(level.id))
                }.toPersistentList(),
            )
        }

        val duplicatedDescriptors = source.descriptors.mapNotNull { descriptor ->
            val mappedCriterionId = criterionIdMap[descriptor.criterionId] ?: return@mapNotNull null
            val mappedLevelKey = customLevelIdMap[descriptor.levelKey] ?: descriptor.levelKey
            descriptor.copy(
                rubricId = duplicatedRubricId,
                criterionId = mappedCriterionId,
                levelKey = mappedLevelKey,
            )
        }.sortedWith(compareBy(Descriptor::criterionId, Descriptor::levelKey)).toPersistentList()

        val duplicated = source.copy(
            id = duplicatedRubricId,
            name = newName ?: source.name,
            levelMode = duplicatedLevelMode,
            criteria = duplicatedCriteria,
            descriptors = duplicatedDescriptors,
        )
        rubricRepository.upsertRubric(duplicated).bind()
        duplicated
    }
}
