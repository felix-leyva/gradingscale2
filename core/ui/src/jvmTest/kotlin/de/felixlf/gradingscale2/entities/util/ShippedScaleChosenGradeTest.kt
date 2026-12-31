package de.felixlf.gradingscale2.entities.util

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every scale the app ships or shipped, with every option for the percentage of a chosen grade (#397). */
class ShippedScaleChosenGradeTest {
    private val generator = ResourceGradeScaleGenerator(
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val immediate = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
        },
    )

    private suspend fun scales(): List<GradeScale> {
        val shipped = generator.getGradeScales()
        val retired = generator.getRetiredGradeScales()
        assertTrue(shipped.isNotEmpty() && retired.isNotEmpty())
        return shipped + retired
    }

    private fun GradeScale.percentages(settings: CalculationSettings): List<Double?> {
        val strategy = CalculationStrategies.chosenGrade(settings)
        return sortedGrades.map { strategy.percentageOrNull(this, it.namedGrade) }
    }

    @Test
    fun `the percentage and its text give back the chosen grade`() = runTest {
        val wrong = scales().flatMap { scale -> allSettings.flatMap { wrongGrades(scale, it) } }

        assertEquals(emptyList(), wrong.take(REPORTED), "${wrong.size} wrong grades")
    }

    private fun wrongGrades(scale: GradeScale, settings: CalculationSettings): List<String> =
        scale.sortedGrades.zip(scale.percentages(settings)).mapNotNull { (grade, percentage) ->
            val text = percentage?.let { CalculationStrategies.resultRounding(settings).percentText(it, scale) }
            val read = percentage?.let { scale.gradeByPercentageOrNull(it) }?.uuid
            val readFromText = text?.toDoubleOrNull()?.let { scale.gradeByPercentageOrNull(it / 100) }?.uuid
            "${scale.gradeScaleName}, ${grade.namedGrade}, $settings: $percentage is $read, $text is $readFromText"
                .takeIf { read != grade.uuid || readFromText != grade.uuid }
        }

    @Test
    fun `lowest is the threshold, middle the rubric level and the best grade can be 100 percent`() = runTest {
        scales().forEach { scale ->
            val thresholds = scale.sortedGrades.map { scale.getPercentageOrNull(it.namedGrade) }
            assertEquals(thresholds, scale.percentages(CalculationSettings(ChosenGradePercentage.Lowest)), scale.gradeScaleName)

            val midpoints = Levels.forGradeScale(scale).map { it.midpoint }
            assertEquals<List<Double?>>(
                midpoints,
                scale.percentages(CalculationSettings(ChosenGradePercentage.Middle)),
                scale.gradeScaleName,
            )

            assertEquals(1.0, scale.percentages(CalculationSettings(ChosenGradePercentage.Highest)).first(), scale.gradeScaleName)
        }
    }

    private companion object {
        val allSettings = ChosenGradePercentage.entries.flatMap { option -> ShownDecimals.entries.map { CalculationSettings(option, it) } }
        const val REPORTED = 10
    }
}
