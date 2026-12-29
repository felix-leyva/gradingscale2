package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorResolver
import de.felixlf.gradingscale2.entities.rubric.GradingLevelLookup
import de.felixlf.gradingscale2.entities.rubric.LeafCriterionResult
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.features.rubric.components.levels.gradeBadgeText
import de.felixlf.gradingscale2.utils.fractionToPercentText
import de.felixlf.gradingscale2.utils.gradedPercentText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.roundToInt

private const val PERCENT = 100

/**
 * Options and choice of the leaves of one student. Levels are Levels.forRubric, the list the calculator resolves values
 * from, and graded-ness is the calculator's (LeafCriterionResult), so a card never shows a grade the result ignores.
 */
internal class GradingLeafItemBuilder(
    private val rubric: Rubric,
    private val gradeScale: GradeScale,
    private val grades: ImmutableList<CriterionGrade>,
) {
    val levels: ImmutableList<RubricLevel> = Levels.forRubric(rubric, gradeScale)

    fun build(criterion: Criterion, leaf: LeafCriterionResult): GradingLeafItem {
        val grade = grades.firstOrNull { it.criterionId == criterion.id }
        val chosenKey = grade?.takeIf { leaf.isGraded }?.let(::chosenLevel)?.key
        val exactPercentText = grade?.takeUnless { leaf.isDamaged }?.exactPercent?.gradedPercentText()
        val options = levels.mapIndexed { index, level ->
            option(criterion.id, index, level, isSelected = level.key == chosenKey, exactPercentText = exactPercentText)
        }.toImmutableList()
        return GradingLeafItem(
            criterionId = criterion.id,
            name = criterion.name,
            shareText = leaf.effectiveWeight.fractionToPercentText(),
            weightText = criterion.weight.fractionToPercentText(),
            choice = options.firstOrNull { it.isSelected }?.toChoice(exactPercentText),
            options = options,
            isDamaged = leaf.isDamaged,
            isLevelGone = leaf.isLevelGone,
        )
    }

    /** A stored key whose level is gone still counts when it has an exact value: its level is looked up from it. */
    private fun chosenLevel(grade: CriterionGrade): RubricLevel? = levels.firstOrNull { it.key == grade.levelKey }
        ?: grade.exactPercent?.let { GradingLevelLookup.levelFor(it, levels, gradeScale) }

    private fun option(
        criterionId: String,
        index: Int,
        level: RubricLevel,
        isSelected: Boolean,
        exactPercentText: String?,
    ): GradingLevelOption {
        val descriptor = DescriptorResolver.resolve(rubric.descriptors, criterionId, level)
        val isGradeLevel = level.grade != null
        return GradingLevelOption(
            levelKey = level.key,
            badgeText = if (isGradeLevel) gradeBadgeText(level.name) else "${index + 1}",
            rampIndex = index.takeUnless { isGradeLevel },
            text = descriptor.text,
            isFallback = descriptor.isFallback,
            levelName = level.name,
            isGradeLevel = isGradeLevel,
            startPercent = (level.startPercent * PERCENT).roundToInt(),
            endPercent = (level.endPercent * PERCENT).roundToInt(),
            isSelected = isSelected,
            enteredPercentText = exactPercentText?.takeIf { isSelected },
        )
    }

    private fun GradingLevelOption.toChoice(exactPercentText: String?) = GradingLeafChoice(
        levelKey = levelKey,
        badgeText = badgeText,
        rampIndex = rampIndex,
        text = text,
        isFallback = isFallback,
        levelName = levelName,
        isGradeLevel = isGradeLevel,
        exactPercentText = exactPercentText,
    )
}
