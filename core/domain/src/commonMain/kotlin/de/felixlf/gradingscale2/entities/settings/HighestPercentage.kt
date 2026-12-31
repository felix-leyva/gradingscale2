package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.shownPercentBelow

/** The largest percentage with [decimals] before the next grade; a grade narrower than such a step gets more decimals. */
internal class HighestPercentage(private val decimals: Int) : ChosenGradeStrategy {
    override fun percentageOrNull(gradeScale: GradeScale, gradeName: String): Double? {
        val chosen = ChosenGrade.of(gradeScale, gradeName) ?: return null
        val nextThreshold = chosen.nextThreshold ?: return 1.0
        // Below a next grade that starts at 0 this gives a value under 0, which is never the own one: it reads as that grade.
        return chosen.firstOwn((decimals..FINEST_DECIMALS).asSequence().map { shownPercentBelow(nextThreshold, it) })
    }

    private companion object {
        /** One more, and a step would be as small as the tolerance with which a threshold counts as reached. */
        const val FINEST_DECIMALS = 6
    }
}
