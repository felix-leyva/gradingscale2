package de.felixlf.gradingscale2.entities.features.settings

import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import de.felixlf.gradingscale2.utils.fractionToPercentText

/**
 * The numbers that explain the rounding, without a percent sign. [percentText] is what the calculators write for [pointsText]
 * of [totalPointsText]. The two others stand for typed numbers, so they never change: a result of [belowNextText] does not
 * read as [nextGradeText].
 */
internal data class RoundingExample(
    val pointsText: String,
    val totalPointsText: String,
    val percentText: String,
    val nextGradeText: String,
    val belowNextText: String,
) {
    companion object {
        private const val POINTS = 17.0
        private const val TOTAL_POINTS = 30.0
        private const val NEXT_GRADE = 0.81
        private const val BELOW_NEXT = 0.806

        fun of(settings: CalculationSettings) = RoundingExample(
            pointsText = POINTS.stringWithDecimals(),
            totalPointsText = TOTAL_POINTS.stringWithDecimals(),
            percentText = CalculationStrategies.resultRounding(settings).percentText(POINTS / TOTAL_POINTS, gradeScale = null),
            nextGradeText = NEXT_GRADE.fractionToPercentText(),
            belowNextText = BELOW_NEXT.fractionToPercentText(),
        )
    }
}
