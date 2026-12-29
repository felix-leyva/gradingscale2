package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.MainCriterionResult
import de.felixlf.gradingscale2.entities.rubric.RubricResult
import de.felixlf.gradingscale2.features.rubric.components.levels.gradeBadgeText
import de.felixlf.gradingscale2.utils.fractionToPercentText
import de.felixlf.gradingscale2.utils.gradedPercentText
import kotlinx.collections.immutable.toImmutableList

/** RubricResult → result bar and calculation rows; the one place where their number formatting lives. */
internal object GradingResultSummaryBuilder {
    /** [result] must be calculated for [rubric]: its mainCriteria follow rubric.criteria one to one. */
    fun build(rubric: Rubric, result: RubricResult): GradingResultSummary {
        val gradeName = result.finalGrade?.namedGrade
        return GradingResultSummary(
            isFinal = result.isFinal,
            gradedCount = result.gradedLeafCount,
            totalCount = result.totalLeafCount,
            percentText = result.finalPercentage?.gradedPercentText(),
            gradeName = gradeName,
            gradeBadgeText = gradeName?.let(::gradeBadgeText),
            rows = rubric.criteria.zip(result.mainCriteria, ::row).toImmutableList(),
            totalWeightText = rubric.criteria.sumOf { it.weight }.fractionToPercentText(),
        )
    }

    /** Subtotal and contribution are null until the whole main is graded (RubricCalculator), so are the texts. */
    private fun row(main: Criterion, mainResult: MainCriterionResult) = GradingCalculationRow(
        criterionId = main.id,
        name = main.name,
        weightText = main.weight.fractionToPercentText(),
        gradedCount = mainResult.gradedCount,
        totalCount = mainResult.totalCount,
        subtotalPercentText = mainResult.subtotalPercentage?.gradedPercentText(),
        subtotalGradeName = mainResult.subtotalGrade?.namedGrade,
        pointsText = mainResult.weightedContribution?.pointsText(),
        damagedCount = mainResult.damagedCount,
        levelGoneCount = mainResult.levelGoneCount,
    )
}
