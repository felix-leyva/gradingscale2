package de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradePercentRange
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import de.felixlf.gradingscale2.utils.fractionToPercentText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

internal data class WeightedGradeDialogUIState(
    val gradeScale: GradeScale?,
    val percentage: Double?,
    val weight: Double?,
    val rounding: ResultRounding = CalculationStrategies.defaultRounding,
) {
    val grades: ImmutableList<Grade> = gradeScale?.grades?.toImmutableList() ?: persistentListOf()

    val gradeNameString = percentage?.let { gradeScale?.nameByPercentage(it) } ?: ""

    /** The exact numbers behind the texts of the fields. */
    val percentage100: Double? = percentage?.let { it * FULL_PERCENT }
    val points: Double? = percentage?.let { part -> weight?.let { total -> part * total } }

    val percentageString: String = percentage?.let { rounding.percentText(it, gradeScale) } ?: ""
    val weightString: String = weight?.stringWithDecimals() ?: ""
    val relativeWeightString: String =
        weight?.let { total -> points?.let { rounding.pointsText(it, total, gradeScale) } } ?: ""

    /** The button that says what the percentage already is; a new grade starts at 100%. */
    val quickPercent: QuickPercent? = percentage?.let { QuickPercent.of(it) }

    val gradeRange: WeightedGradeRange? =
        percentage?.let { gradeScale?.percentRangeAt(it, rounding.decimals) }?.let(::rangeTexts)

    /** What the state will be once [quickPercent] is set, for the texts its button writes into the fields. */
    fun after(quickPercent: QuickPercent): WeightedGradeDialogUIState = copy(percentage = quickPercent.fraction)

    /** The end has the decimals it was found with, so writing it out changes nothing. */
    private fun rangeTexts(range: GradePercentRange): WeightedGradeRange {
        val endText = range.end.fractionToPercentText(FINEST_DECIMALS)
        val startText = startTexts(range).firstOrNull { it.toDouble() <= endText.toDouble() } ?: endText
        return WeightedGradeRange(
            gradeName = range.gradeName,
            startText = startText,
            endText = endText.takeUnless { it == startText || range.end == range.start },
        )
    }

    /** As in the scale, with more decimals for a start that would read above the end: 91.995 to 91.999. */
    private fun startTexts(range: GradePercentRange): Sequence<String> =
        (THRESHOLD_DECIMALS..FINEST_DECIMALS).asSequence().map { range.start.fractionToPercentText(it) }

    private companion object {
        const val FULL_PERCENT = 100.0
        const val THRESHOLD_DECIMALS = 2
        const val FINEST_DECIMALS = 6
    }
}
