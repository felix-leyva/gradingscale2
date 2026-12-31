package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.MainCriterionResult
import de.felixlf.gradingscale2.entities.rubric.RubricResult
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.features.rubric.components.levels.gradeBadgeText
import de.felixlf.gradingscale2.utils.fractionToPercentText
import kotlinx.collections.immutable.toImmutableList

/** RubricResult → result bar and calculation rows; the one place where their number formatting lives. */
internal object GradingResultSummaryBuilder {
    /** [result] must be calculated for [rubric] and [gradeScale]: its mainCriteria follow rubric.criteria one to one. */
    fun build(rubric: Rubric, gradeScale: GradeScale, result: RubricResult, rounding: ResultRounding): GradingResultSummary {
        val gradeName = result.finalGrade?.namedGrade
        return GradingResultSummary(
            isFinal = result.isFinal,
            gradedCount = result.gradedLeafCount,
            totalCount = result.totalLeafCount,
            percentText = result.finalPercentage?.let { rounding.percentText(it, gradeScale) },
            calculationPercentText = result.finalPercentage?.let { CalculationStrategies.calculationSheet.percentText(it, gradeScale) },
            gradeName = gradeName,
            gradeBadgeText = gradeName?.let(::gradeBadgeText),
            rows = rubric.criteria.zip(result.mainCriteria) { main, mainResult -> row(main, mainResult, gradeScale) }.toImmutableList(),
            totalWeightText = rubric.criteria.sumOf { it.weight }.fractionToPercentText(),
        )
    }

    /** Subtotal and contribution are null until the whole main is graded (RubricCalculator), so are the texts. */
    private fun row(main: Criterion, mainResult: MainCriterionResult, gradeScale: GradeScale) = GradingCalculationRow(
        criterionId = main.id,
        name = main.name,
        weightText = main.weight.fractionToPercentText(),
        gradedCount = mainResult.gradedCount,
        totalCount = mainResult.totalCount,
        subtotalPercentText = mainResult.subtotalPercentage?.let { CalculationStrategies.calculationSheet.percentText(it, gradeScale) },
        subtotalGradeName = mainResult.subtotalGrade?.namedGrade,
        pointsText = mainResult.weightedContribution?.pointsText(),
        damagedCount = mainResult.damagedCount,
        levelGoneCount = mainResult.levelGoneCount,
    )
}
