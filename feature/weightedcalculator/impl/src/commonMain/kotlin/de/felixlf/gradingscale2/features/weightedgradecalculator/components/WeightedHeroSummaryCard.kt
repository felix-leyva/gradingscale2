package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeSummary
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeWithName
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.gradeColors
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_total_weight
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_summary_title
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_points_of_total
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_add_below
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import de.felixlf.gradingscale2.utils.localizedDecimals

@Composable
internal fun WeightedHeroSummaryCard(
    weightedGradeSummary: WeightedGradeSummary?,
    weightedGrades: ImmutableList<WeightedGradeWithName>,
    totalWeight: Double,
    scaleName: String?,
    modifier: Modifier = Modifier,
) {
    val gradeColors = MaterialTheme.gradeColors
    val currentPercentage = weightedGradeSummary?.weightedPercentageDouble ?: 0.0
    val resultingGradeColor = gradeColors.forPercentage(currentPercentage)

    val animatedProgress by animateFloatAsState(
        targetValue = currentPercentage.toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
    )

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
            // Header with scale name or screen title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = scaleName ?: stringResource(Res.string.weighted_grade_summary_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (weightedGrades.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.weighted_calculator_total_weight,
                                (weightedGradeSummary?.totalPoints ?: totalWeight.stringWithDecimals()).localizedDecimals(),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Main Content: Donut Chart on the left, Detailed Metrics on the right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The Hero Donut Chart
                WeightedDonutChart(
                    weightedGrades = weightedGrades,
                    totalWeight = totalWeight,
                    resultingGradeColor = resultingGradeColor,
                    resultingGradeName = weightedGradeSummary?.totalGradeName ?: "-",
                )

                Spacer(modifier = Modifier.width(20.dp))

                // Stats and Percentage
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (weightedGradeSummary != null && weightedGrades.isNotEmpty()) {
                        Text(
                            text = weightedGradeSummary.weightedPercentage.localizedDecimals(),
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = stringResource(
                                Res.string.weighted_calculator_points_of_total,
                                weightedGradeSummary.earnedPoints.localizedDecimals(),
                                weightedGradeSummary.totalPoints.localizedDecimals(),
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Smooth progress bar
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = resultingGradeColor.badgeColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round,
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = gradeCountText(weightedGrades.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    } else {
                        Text(
                            text = "-",
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(Res.string.weighted_calculator_add_below),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }
    }
}

@FormFactorPreviews
@Preview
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
