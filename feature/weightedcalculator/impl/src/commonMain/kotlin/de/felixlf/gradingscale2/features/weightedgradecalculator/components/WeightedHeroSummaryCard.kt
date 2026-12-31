package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_summary_title
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeSummary
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeWithName
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.gradeColors
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WeightedHeroSummaryCard(
    weightedGradeSummary: WeightedGradeSummary?,
    weightedGrades: ImmutableList<WeightedGradeWithName>,
    totalWeight: Double,
    scaleName: String?,
    modifier: Modifier = Modifier,
) {
    val gradeColors = MaterialTheme.gradeColors
    val resultingGradeColor = gradeColors.forPercentage(weightedGradeSummary?.weightedPercentageDouble ?: 0.0)
    val summary = weightedGradeSummary?.takeIf { weightedGrades.isNotEmpty() }

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            WeightedSummaryHeader(
                title = scaleName ?: stringResource(Res.string.weighted_grade_summary_title),
                totalWeight = (weightedGradeSummary?.totalPoints ?: totalWeight.stringWithDecimals())
                    .takeIf { weightedGrades.isNotEmpty() },
            )

            Spacer(modifier = Modifier.height(16.dp))

            BesideOrBelow(
                leading = {
                    WeightedDonutChart(
                        weightedGrades = weightedGrades,
                        totalWeight = totalWeight,
                        resultingGradeColor = resultingGradeColor,
                        resultingGradeName = weightedGradeSummary?.totalGradeName ?: "-",
                    )
                },
                content = {
                    if (summary != null) {
                        WeightedSummaryStats(summary, weightedGrades.size, barColor = resultingGradeColor.badgeColor)
                    } else {
                        WeightedSummaryNoStats()
                    }
                },
                gap = 20.dp,
                mayWrap = summary == null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@FormFactorPreviews
@Preview
@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun WeightedHeroSummaryCardPreview() = AppTheme {
    WeightedHeroSummaryCard(
        weightedGradeSummary = WeightedGradeSummary(
            weightedPercentage = "88.5 %",
            weightedPercentageDouble = 0.885,
            totalGradeName = "2+",
            earnedPoints = "17.7",
            totalPoints = "20.0",
        ),
        weightedGrades = persistentListOf(
            WeightedGradeWithName(
                grade = WeightedGrade(percentage = 0.90, weight = 10.0, uuid = "1"),
                name = "Exam 1",
                percentText = "90",
                pointsText = "9",
            ),
            WeightedGradeWithName(
                grade = WeightedGrade(percentage = 0.87, weight = 10.0, uuid = "2"),
                name = "Exam 2",
                percentText = "87",
                pointsText = "8.7",
            ),
        ),
        totalWeight = 20.0,
        scaleName = "Standard High School (1-6)",
        modifier = Modifier.padding(16.dp),
    )
}
