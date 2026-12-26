package de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import de.felixlf.gradingscale2.utils.PercentRounding
import de.felixlf.gradingscale2.utils.fractionToPercentText
import de.felixlf.gradingscale2.utils.gradedPointsText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

internal data class WeightedGradeDialogUIState(
    val gradeScale: GradeScale?,
    val percentage: Double?,
    val weight: Double?,
) {
    val grades: ImmutableList<Grade> = gradeScale?.grades?.toImmutableList() ?: persistentListOf()

    val gradeNameString = percentage?.let { gradeScale?.nameByPercentage(it) } ?: ""

    // Cut, not rounded: the text must not show a threshold that [gradeNameString] has not reached. Unlike
    // gradedPercentText it is not capped, so an out-of-range value still reads as itself.
    val percentageString = percentage?.let {
        (it + RubricCalculator.THRESHOLD_EPSILON).fractionToPercentText(rounding = PercentRounding.Truncate)
    } ?: ""
    val weightString = weight?.stringWithDecimals() ?: ""
    val relativeWeightString = weight?.let { total -> percentage?.let { pointsText(it * total, total) } } ?: ""

    private fun pointsText(points: Double, total: Double): String =
        gradeScale?.gradedPointsText(points, total) ?: points.stringWithDecimals()
}
