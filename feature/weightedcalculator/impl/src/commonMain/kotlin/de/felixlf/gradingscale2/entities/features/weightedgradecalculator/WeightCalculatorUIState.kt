package de.felixlf.gradingscale2.entities.features.weightedgradecalculator

import androidx.compose.runtime.Stable
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeSummary
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeWithName
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Stable
internal class WeightCalculatorUIState(
    val gradeScaleNameAndIds: ImmutableList<GradeScaleNameAndId>,
    val selectedGradeScale: GradeScale?,
    val grades: ImmutableList<WeightedGrade>,
    val selectedGrade: WeightedGrade?,
    /** The list of scales has not arrived yet, so an empty one says nothing. */
    val isLoading: Boolean = false,
    val rounding: ResultRounding = CalculationStrategies.defaultRounding,
) {
    /** Lasts until the teacher creates or imports a scale: deleted built-in scales do not come back. */
    val hasNoGradeScales: Boolean = !isLoading && gradeScaleNameAndIds.isEmpty()

    val totalWeight: Double = grades.sumOf { it.weight }

    /** Never [totalWeight] as it is: 0.4 + 0.3 + 0.2 + 0.1 adds up to 1.0000000000000002. */
    val totalWeightText: String = totalWeight.stringWithDecimals()

    val weightedGradeSummary = selectedGradeScale?.let { gradeScale ->
        if (grades.isEmpty()) return@let null
        val totalPoints = grades.sumOf { it.percentage * it.weight }
        val weightedPercentage = if (totalWeight.isFinite() && totalWeight > 0.0 && totalPoints.isFinite()) {
            (totalPoints / totalWeight).coerceIn(0.0, 1.0)
        } else {
            0.0
        }
        val totalGradeName = gradeScale.nameByPercentage(weightedPercentage)
        WeightedGradeSummary(
            totalGradeName = totalGradeName,
            weightedPercentage = "${rounding.percentText(weightedPercentage, gradeScale)} %",
            earnedPoints = rounding.pointsText(totalPoints, totalWeight, gradeScale),
            totalPoints = totalWeightText,
            weightedPercentageDouble = weightedPercentage,
        )
    }

    val weightedGrades = selectedGradeScale?.let { gradeScale ->
        grades.map { grade ->
            WeightedGradeWithName(
                grade = grade,
                name = gradeScale.nameByPercentage(grade.percentage),
                percentText = rounding.percentText(grade.percentage, gradeScale),
                pointsText = rounding.pointsText(grade.weight * grade.percentage, grade.weight, gradeScale),
            )
        }.toImmutableList()
    } ?: persistentListOf()
}
