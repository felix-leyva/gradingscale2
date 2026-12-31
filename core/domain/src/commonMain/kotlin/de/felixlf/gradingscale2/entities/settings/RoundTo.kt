package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.util.stringWithDecimals

/**
 * Half up to [decimals], unless that text would earn another grade than the exact number: then it is cut, then raised, and
 * only if all three mislead it gets one more decimal. A data class, so that the flow can tell that nothing changed.
 */
internal data class RoundTo(override val decimals: Int) : ResultRounding {
    override fun percentText(percentage: Double, gradeScale: GradeScale?): String {
        val percent = CleanDecimal(percentage * FULL_PERCENT)
        val scale = gradeScale.withGrades() ?: return percent.halfUp(decimals)
        return percent.firstText { scale.givesSameGrade(it / FULL_PERCENT, percentage) } ?: percent.halfUp(FINEST_DECIMALS)
    }

    override fun pointsText(points: Double, totalPoints: Double, gradeScale: GradeScale?): String {
        if (reachesTotal(points, totalPoints)) return totalPoints.stringWithDecimals()
        val clean = CleanDecimal(points)
        val scale = gradeScale.withGrades() ?: return clean.halfUp(decimals)
        return clean.firstText { scale.isPointsText(it, points, totalPoints) } ?: clean.halfUp(FINEST_DECIMALS)
    }

    /**
     * The last grade also catches everything below its own threshold, so "gives the same grade" alone would accept fewer
     * points than it starts at.
     */
    override fun neededPointsText(points: Double, totalPoints: Double, gradeScale: GradeScale?): String {
        if (reachesTotal(points, totalPoints)) return totalPoints.stringWithDecimals()
        val clean = CleanDecimal(points)
        val scale = gradeScale.withGrades() ?: return clean.raised(decimals)
        return clean.firstText { it >= clean.value && scale.isPointsText(it, points, totalPoints) } ?: clean.raised(FINEST_DECIMALS)
    }

    private fun GradeScale?.withGrades(): GradeScale? = this?.takeIf { it.sortedGrades.isNotEmpty() }

    private fun CleanDecimal.firstText(isRight: (Double) -> Boolean): String? = (decimals..FINEST_DECIMALS)
        .asSequence()
        .flatMap { sequenceOf(halfUp(it), cut(it), raised(it)) }
        .firstOrNull { isRight(it.toDouble()) }

    /**
     * All points read like the total, which stays as typed: "27 of 27.5" would not look like 100 %. The clean numbers are
     * compared too, because the noise of a sum can lie above the total.
     */
    private fun reachesTotal(points: Double, totalPoints: Double): Boolean =
        points / totalPoints in (1.0 - RubricCalculator.THRESHOLD_EPSILON)..1.0 ||
            CleanDecimal(points).value == CleanDecimal(totalPoints).value

    private fun GradeScale.isPointsText(shown: Double, points: Double, totalPoints: Double): Boolean =
        shown <= totalPoints && givesSameGrade(shown / totalPoints, points / totalPoints)

    private fun GradeScale.givesSameGrade(shown: Double, exact: Double): Boolean =
        gradeByPercentageOrNull(shown)?.uuid == gradeByPercentageOrNull(exact)?.uuid

    private companion object {
        const val FULL_PERCENT = 100.0

        /** One more, and a step of a percentage would be near the tolerance with which a threshold counts as reached. */
        const val FINEST_DECIMALS = 6
    }
}
