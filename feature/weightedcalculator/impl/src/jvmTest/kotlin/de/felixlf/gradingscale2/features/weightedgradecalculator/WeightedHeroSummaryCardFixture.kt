package de.felixlf.gradingscale2.features.weightedgradecalculator

import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeSummary
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeWithName
import kotlinx.collections.immutable.persistentListOf

/** Contents of the result card, for its layout test and its renders (#401). */
internal object WeightedHeroSummaryCardFixture {
    const val LONG_SCALE_NAME = "Standard High School (1-6), upper level"

    val grades = persistentListOf(
        WeightedGradeWithName(
            grade = WeightedGrade(percentage = 0.95, weight = 30.25, uuid = "1"),
            name = "1",
            percentText = "95",
            pointsText = "28.74",
        ),
        WeightedGradeWithName(
            grade = WeightedGrade(percentage = 0.88, weight = 10.0, uuid = "2"),
            name = "2+",
            percentText = "88",
            pointsText = "8.8",
        ),
    )

    val longSummary = WeightedGradeSummary(
        totalGradeName = "2+",
        weightedPercentage = "87.65 %",
        earnedPoints = "37.55",
        totalPoints = "40.25",
        weightedPercentageDouble = 0.8765,
    )

    val shortSummary = WeightedGradeSummary(
        totalGradeName = "2+",
        weightedPercentage = "90 %",
        earnedPoints = "2.7",
        totalPoints = "3",
        weightedPercentageDouble = 0.9,
    )
}
