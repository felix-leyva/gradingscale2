package de.felixlf.gradingscale2.entities.sync

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

internal object RubricBodyMapper {
    private const val ONE_PER_GRADE = "ONE_PER_GRADE"
    private const val CUSTOM = "CUSTOM"

    fun toBody(rubric: Rubric): RubricBody {
        val canonical = rubric.canonicalForSync()
        return RubricBody(
            name = canonical.name,
            subject = canonical.subject,
            gradeScaleId = canonical.gradeScaleId,
            levelMode = levelModeName(canonical.levelMode),
            levels = storedLevels(canonical).map { LevelBody(it.id, it.name, it.startPercent) },
            criteria = canonical.criteria.map(::toCriterionBody),
            descriptors = canonical.descriptors.map { DescriptorBody(it.criterionId, it.levelKey, it.text) },
            isDraft = canonical.isDraft,
        )
    }

    /** Throws `IllegalArgumentException` for values the models refuse or a level mode this app does not know. */
    fun toRubric(id: String, body: RubricBody): Rubric {
        val levels = body.levels.map { CustomLevel(it.id, it.name, it.startPercent) }.toPersistentList()
        val levelMode = toLevelMode(body.levelMode, levels)
        return Rubric(
            id = id,
            name = body.name,
            subject = body.subject,
            gradeScaleId = body.gradeScaleId,
            levelMode = levelMode,
            criteria = body.criteria.map(::toCriterion).toPersistentList(),
            descriptors = body.descriptors.map { Descriptor(id, it.criterionId, it.levelKey, it.text) }.toPersistentList(),
            isDraft = body.isDraft,
            deletedScaleLevels = deletedScaleLevels(levelMode, levels),
        ).canonicalForSync()
    }

    private fun levelModeName(levelMode: LevelMode): String = when (levelMode) {
        LevelMode.OnePerGrade -> ONE_PER_GRADE
        is LevelMode.Custom -> CUSTOM
    }

    private fun toLevelMode(name: String, levels: PersistentList<CustomLevel>): LevelMode = when (name) {
        ONE_PER_GRADE -> LevelMode.OnePerGrade
        CUSTOM -> LevelMode.Custom(levels)
        else -> throw IllegalArgumentException("Unknown level mode")
    }

    private fun storedLevels(rubric: Rubric): List<CustomLevel> = when (val levelMode = rubric.levelMode) {
        LevelMode.OnePerGrade -> rubric.deletedScaleLevels
        is LevelMode.Custom -> levelMode.levels
    }

    private fun deletedScaleLevels(levelMode: LevelMode, levels: PersistentList<CustomLevel>): PersistentList<CustomLevel> =
        when (levelMode) {
            LevelMode.OnePerGrade -> levels
            is LevelMode.Custom -> persistentListOf()
        }

    private fun toCriterionBody(criterion: Criterion) = CriterionBody(
        id = criterion.id,
        name = criterion.name,
        weight = criterion.weight,
        subCriteria = criterion.subCriteria.map { SubCriterionBody(it.id, it.name, it.weight) },
    )

    private fun toCriterion(body: CriterionBody) = Criterion(
        id = body.id,
        name = body.name,
        weight = body.weight,
        subCriteria = body.subCriteria.map { Criterion(it.id, it.name, it.weight) }.toPersistentList(),
    )
}
