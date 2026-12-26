package de.felixlf.gradingscale2.entities.util

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.utils.gradedPointsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every shipped scale, checked against exact integer arithmetic: points on and around each threshold (#146). */
class ShippedScaleThresholdTest {

    private val generator = ResourceGradeScaleGenerator(
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val immediate = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
        },
    )

    @Test
    fun `points in steps of 0_05 get the grade exact arithmetic gives, for totals 1 to 100`() = runTest {
        val scales = generator.getGradeScales()
        assertTrue(scales.isNotEmpty())

        val wrong = scales.flatMap { scale -> (1..100).flatMap { total -> wrongGrades(scale, total) } }

        assertEquals(emptyList(), wrong.take(REPORTED), "${wrong.size} wrong grades")
    }

    @Test
    fun `the shown points earn the same grade as the points around every threshold`() = runTest {
        val scales = generator.getGradeScales()

        val wrong = scales.flatMap { scale -> (1..100).flatMap { total -> misleadingTexts(scale, total) } }

        assertEquals(emptyList(), wrong.take(REPORTED), "${wrong.size} misleading texts")
    }

    private fun misleadingTexts(scale: GradeScale, total: Int): List<String> {
        val sized = scale.copy(totalPoints = total.toDouble())
        return sized.sortedPointedGrades
            .flatMap { threshold -> OFFSETS.map { (threshold.points + it).coerceIn(0.0, sized.totalPoints) } }
            .mapNotNull { points ->
                val shown = sized.gradedPointsText(points, sized.totalPoints)
                val real = sized.gradeByPointsOrNull(points)?.namedGrade
                val read = sized.gradeByPointsOrNull(shown.toDouble())?.namedGrade
                "${scale.gradeScaleName}: $points of $total shows $shown ($read), is $real".takeIf { read != real }
            }
    }

    private fun wrongGrades(scale: GradeScale, total: Int): List<String> {
        val sized = scale.copy(totalPoints = total.toDouble())
        return (0..total * HUNDREDTHS step STEP).mapNotNull { hundredths ->
            val expected = exactGrade(scale, hundredths, total)
            val actual = sized.gradeByPointsOrNull(hundredths / HUNDREDTHS.toDouble())?.namedGrade
            "${scale.gradeScaleName}: ${hundredths / 100.0} of $total is $actual, expected $expected".takeIf { actual != expected }
        }
    }

    /** `hundredths / (100 × total) >= threshold / 10000`, cross-multiplied so nothing is rounded. */
    private fun exactGrade(scale: GradeScale, hundredths: Int, total: Int): String {
        val reached = scale.sortedGrades.firstOrNull {
            hundredths * BASIS_POINTS >= (it.percentage * BASIS_POINTS).roundToLong() * total * HUNDREDTHS
        }
        return (reached ?: scale.sortedGrades.last()).namedGrade
    }

    private companion object {
        const val HUNDREDTHS = 100
        const val STEP = 5
        const val BASIS_POINTS = 10_000L
        const val REPORTED = 10
        val OFFSETS = listOf(-0.005, -0.001, -0.00001, 0.0, 0.00001, 0.001, 0.005)
    }
}
