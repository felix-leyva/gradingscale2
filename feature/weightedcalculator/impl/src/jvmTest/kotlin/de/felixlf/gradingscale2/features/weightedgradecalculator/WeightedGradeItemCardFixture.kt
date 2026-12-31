package de.felixlf.gradingscale2.features.weightedgradecalculator

import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeWithName

/** Partial grades for the layout test and the renders of their card (#418). */
internal object WeightedGradeItemCardFixture {
    /** Weight "1", share "50 %". */
    val short = WeightedGradeWithName(
        grade = WeightedGrade(percentage = 0.95, weight = 1.0, uuid = "1"),
        name = "1",
        percentText = "95",
        pointsText = "0.95",
    )
    const val SHORT_TOTAL_WEIGHT = 2.0

    /** Weight "12.5", share "33.33 %". */
    val long = WeightedGradeWithName(
        grade = WeightedGrade(percentage = 0.8765, weight = 12.5, uuid = "2"),
        name = "2+",
        percentText = "87.65",
        pointsText = "10.96",
    )
    const val LONG_TOTAL_WEIGHT = 37.5
}
