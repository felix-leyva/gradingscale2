package de.felixlf.gradingscale2.entities.util

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every scale the app ships or shipped: a number beside a grade, read back, earns that grade with every option (#398). */
class ShippedScaleRoundingTest {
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

    @Test
    fun `a percentage reads as its grade`() = runTest {
        val wrong = scales().asSequence().flatMap { scale ->
            percentagesFor(scale).flatMap { percentage ->
                roundings.asSequence().mapNotNull { rounding ->
                    val exact = ExactNumber(percentage * 100, unit = 100.0, fraction = percentage, scale)
                    problem(exact, rounding.percentText(percentage, scale), rounding)
                }
            }
        }
        assertNone(wrong)
    }

    @Test
    fun `points read as their grade`() = runTest {
        val wrong = scales().asSequence().flatMap { scale ->
            totals.asSequence().flatMap { total ->
                pointsFor(scale, total).flatMap { points ->
                    roundings.asSequence().mapNotNull { rounding ->
                        val exact = ExactNumber(points, unit = total, fraction = points / total, scale)
                        problem(exact, rounding.pointsText(points, total, scale), rounding)
                    }
                }
            }
        }
        assertNone(wrong)
    }

    @Test
    fun `the points a grade starts at are enough for it`() = runTest {
        val wrong = scales().asSequence().flatMap { scale ->
            totals.asSequence().flatMap { total ->
                scale.sortedGrades.asSequence().flatMap { grade ->
                    roundings.asSequence().mapNotNull { rounding ->
                        val points = grade.percentage * total
                        val exact = ExactNumber(points, unit = total, fraction = grade.percentage, scale)
                        problem(exact, rounding.neededPointsText(points, total, scale), rounding, isMinimum = true)
                    }
                }
            }
        }
        assertNone(wrong)
    }

    private fun assertNone(problems: Sequence<String>) {
        val all = problems.toList()
        assertEquals(emptyList(), all.take(REPORTED), "${all.size} misleading texts")
    }

    private fun problem(exact: ExactNumber, text: String, rounding: ResultRounding, isMinimum: Boolean = false): String? {
        val shown = text.toDouble()
        val expected = exact.expectedText(rounding.decimals, isMinimum)
        val isFewer = isMinimum && BigDecimal(text) < exact.clean
        return "$exact with ${rounding.decimals} decimals reads $text, expected $expected"
            .takeIf { text != expected || !exact.isReadBy(shown) || isFewer }
    }

    /** The rule in exact decimal arithmetic, independent of the texts it checks. */
    private class ExactNumber(val value: Double, val unit: Double, fraction: Double, val scale: GradeScale) {
        val clean: BigDecimal = BigDecimal(value.toString()).setScale(CLEAN_DECIMALS, RoundingMode.HALF_UP)
        private val isAll: Boolean = 1.0 - value / unit <= 1e-9
        private val grade: String? = scale.gradeByPercentageOrNull(fraction)?.uuid

        fun isReadBy(shown: Double): Boolean = scale.gradeByPercentageOrNull(shown / unit)?.uuid == grade

        /** More decimals than chosen come only after every text with fewer was refused. */
        fun expectedText(decimals: Int, isMinimum: Boolean): String? {
            if (isAll) return BigDecimal(unit.toString()).toText()
            return (decimals..FINEST_DECIMALS).firstNotNullOfOrNull { count ->
                listOf(RoundingMode.HALF_UP, RoundingMode.DOWN, RoundingMode.UP)
                    .map { clean.setScale(count, it) }
                    .firstOrNull { it.toDouble() <= unit && isReadBy(it.toDouble()) && (!isMinimum || it >= clean) }
            }?.toText()
        }

        private fun BigDecimal.toText(): String = if (signum() == 0) "0" else stripTrailingZeros().toPlainString()

        override fun toString() = "${scale.gradeScaleName}: $value of $unit"
    }

    private companion object {
        const val REPORTED = 10
        const val CLEAN_DECIMALS = 9
        const val FINEST_DECIMALS = 6
        const val RANDOM_PERCENTAGES = 2000
        const val RANDOM_POINTS = 20

        val roundings = ShownDecimals.entries.map { CalculationStrategies.resultRounding(CalculationSettings(decimals = it)) }
        val totals = (1..100).map { it.toDouble() } + listOf(2.5, 10.5, 27.5, 33.3)
        val percentOffsets = listOf(0.0, 1e-16, 1e-10, 2e-9, 1e-5, 1e-4, 1e-3).flatMap { listOf(-it, it) }
        val pointOffsets = listOf(0.0, 1e-5, 1e-3, 5e-3).flatMap { listOf(-it, it) }

        fun percentagesFor(scale: GradeScale): Sequence<Double> {
            val random = Random(seed = 398)
            val steps = (0..10_000).asSequence().map { it / 10_000.0 }
            val aroundThresholds = scale.sortedGrades.asSequence().flatMap { grade -> percentOffsets.map { grade.percentage + it } }
            val special = sequenceOf(0.806, 0.80999, 0.8099999999999999)
            val anywhere = generateSequence { random.nextDouble() }.take(RANDOM_PERCENTAGES)
            return (steps + aroundThresholds + special + anywhere).map { it.coerceIn(0.0, 1.0) }
        }

        fun pointsFor(scale: GradeScale, total: Double): Sequence<Double> {
            val random = Random(seed = total.toInt())
            val aroundThresholds = scale.sortedGrades.asSequence().flatMap { grade -> pointOffsets.map { grade.percentage * total + it } }
            val anywhere = generateSequence { random.nextDouble() * total }.take(RANDOM_POINTS)
            return (aroundThresholds + anywhere).map { it.coerceIn(0.0, total) }
        }
    }
}
