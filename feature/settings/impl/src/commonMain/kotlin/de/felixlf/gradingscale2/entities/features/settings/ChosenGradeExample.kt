package de.felixlf.gradingscale2.entities.features.settings

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.utils.fractionToPercentText
import kotlinx.collections.immutable.persistentListOf

/** The grade that explains the options. Its percentages come from the rules of the calculators, so they cannot say something else. */
internal object ChosenGradeExample {
    private const val START = 0.81
    private const val NEXT = 0.92
    private const val EXAMPLE = "example"

    /** Needs a grade below: the last grade of a scale reaches down to 0, and its middle with it. */
    private val scale = GradeScale(
        id = EXAMPLE,
        gradeScaleName = EXAMPLE,
        totalPoints = 100.0,
        grades = persistentListOf(grade("next", NEXT), grade(EXAMPLE, START), grade("below", 0.0)),
    )

    val startText: String = START.fractionToPercentText()
    val nextText: String = NEXT.fractionToPercentText()

    fun percentText(settings: CalculationSettings): String =
        CalculationStrategies.chosenGrade(settings).percentageOrNull(scale, EXAMPLE)
            ?.let { CalculationStrategies.resultRounding(settings).percentText(it, scale) }
            .orEmpty()

    private fun grade(name: String, percentage: Double) =
        Grade(namedGrade = name, percentage = percentage, nameOfScale = EXAMPLE, uuid = name)
}
