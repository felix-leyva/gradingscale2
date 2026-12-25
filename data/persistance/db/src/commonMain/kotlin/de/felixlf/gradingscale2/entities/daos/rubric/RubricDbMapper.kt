package de.felixlf.gradingscale2.entities.daos.rubric

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import de.felixlf.gradingscale2.Criterion as DbCriterion
import de.felixlf.gradingscale2.Criterion_grade as DbCriterionGrade
import de.felixlf.gradingscale2.Custom_level as DbCustomLevel
import de.felixlf.gradingscale2.Descriptor as DbDescriptor
import de.felixlf.gradingscale2.Rubric as DbRubric

internal class RubricDbMapper {
    fun levelModeType(levelMode: LevelMode): String = when (levelMode) {
        LevelMode.OnePerGrade -> LEVEL_MODE_ONE_PER_GRADE
        is LevelMode.Custom -> LEVEL_MODE_CUSTOM
    }

    /** Rubric rows with an unreadable level mode are dropped, like incomplete rows elsewhere in this module. */
    fun toRubrics(
        rubrics: List<DbRubric>,
        criteria: List<DbCriterion>,
        customLevels: List<DbCustomLevel>,
        descriptors: List<DbDescriptor>,
    ): ImmutableList<Rubric> {
        val criteriaByRubric = criteria.groupBy { it.rubric_id }
        val customLevelsByRubric = customLevels.groupBy { it.rubric_id }
        val descriptorsByRubric = descriptors.groupBy { it.rubric_id }

        return rubrics.mapNotNull { rubric ->
            toRubric(
                rubric = rubric,
                criteria = criteriaByRubric[rubric.id].orEmpty(),
                customLevels = customLevelsByRubric[rubric.id].orEmpty(),
                descriptors = descriptorsByRubric[rubric.id].orEmpty(),
            ).getOrNull()
        }.toImmutableList()
    }

    /**
     * `None` when `level_mode_type` is not one this app writes: guessing a mode would silently discard
     * custom levels and re-key every grade, which is worse than hiding the corrupt row.
     */
    fun toRubric(
        rubric: DbRubric,
        criteria: List<DbCriterion>,
        customLevels: List<DbCustomLevel>,
        descriptors: List<DbDescriptor>,
    ): Option<Rubric> =
        toLevelMode(rubric.level_mode_type, customLevels).map { levelMode ->
            Rubric(
                id = rubric.id,
                name = rubric.name,
                subject = rubric.subject,
                gradeScaleId = rubric.grade_scale_id,
                levelMode = levelMode,
                criteria = toCriteriaTree(criteria),
                descriptors = descriptors.map(::toDescriptor).toPersistentList(),
                isDraft = rubric.is_draft != 0L,
                deletedScaleLevels = toDeletedScaleLevels(levelMode, customLevels),
            )
        }

    fun toDescriptor(descriptor: DbDescriptor): Descriptor = Descriptor(
        rubricId = descriptor.rubric_id,
        criterionId = descriptor.criterion_id,
        levelKey = descriptor.level_key,
        text = descriptor.text,
    )

    fun toCriterionGrade(grade: DbCriterionGrade): CriterionGrade = CriterionGrade(
        evaluationId = grade.evaluation_id,
        studentId = grade.student_id,
        criterionId = grade.criterion_id,
        levelKey = grade.level_key,
        exactPercent = grade.exact_percent,
    )

    private fun toLevelMode(
        levelModeType: String,
        customLevels: List<DbCustomLevel>,
    ): Option<LevelMode> = when (levelModeType) {
        LEVEL_MODE_ONE_PER_GRADE -> Some(LevelMode.OnePerGrade)
        LEVEL_MODE_CUSTOM -> Some(LevelMode.Custom(levels = toCustomLevels(customLevels)))
        else -> None
    }

    /**
     * A "one per grade" rubric has no custom levels, so its rows can only be the levels of its deleted scale. They have the
     * same columns, so no table and no schema version was added for them.
     */
    private fun toDeletedScaleLevels(levelMode: LevelMode, customLevels: List<DbCustomLevel>): PersistentList<CustomLevel> =
        when (levelMode) {
            LevelMode.OnePerGrade -> toCustomLevels(customLevels)
            is LevelMode.Custom -> persistentListOf()
        }

    private fun toCustomLevels(customLevels: List<DbCustomLevel>): PersistentList<CustomLevel> =
        customLevels
            .sortedBy { it.position }
            .map { level ->
                CustomLevel(
                    id = level.id,
                    name = level.name,
                    startPercent = level.start_percent,
                )
            }
            .toPersistentList()

    private fun toCriteriaTree(criteria: List<DbCriterion>): PersistentList<Criterion> {
        val subCriteriaByParent = criteria
            .filter { it.parent_id != null }
            .sortedBy { it.position }
            .groupBy { it.parent_id }

        return criteria
            .filter { it.parent_id == null }
            .sortedBy { it.position }
            .map { main ->
                Criterion(
                    id = main.id,
                    name = main.name,
                    weight = main.weight,
                    subCriteria = subCriteriaByParent[main.id].orEmpty().map(::toLeafCriterion).toPersistentList(),
                )
            }
            .toPersistentList()
    }

    private fun toLeafCriterion(row: DbCriterion): Criterion = Criterion(
        id = row.id,
        name = row.name,
        weight = row.weight,
    )

    companion object {
        const val LEVEL_MODE_ONE_PER_GRADE = "ONE_PER_GRADE"
        const val LEVEL_MODE_CUSTOM = "CUSTOM"
    }
}
