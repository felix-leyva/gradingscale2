package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_add_below
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_points_of_total
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeSummary
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

/** The numbers of the result: percentage, points, a bar and how many partial grades count. */
@Composable
internal fun WeightedSummaryStats(
    summary: WeightedGradeSummary,
    gradeCount: Int,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = summary.weightedPercentageDouble.toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
    )

    Column(modifier = modifier) {
        WholeLineText(
            text = summary.weightedPercentage.localizedDecimals(),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(4.dp))

        WholeLineText(
            text = stringResource(
                Res.string.weighted_calculator_points_of_total,
                summary.earnedPoints.localizedDecimals(),
                summary.totalPoints.localizedDecimals(),
            ),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { animatedProgress },
            // width(0.dp): the bar is as wide as the column, and its own default width of 240 dp must not count
            // when BesideOrBelow asks how wide the numbers are.
            modifier = Modifier
                .fillMaxWidth()
                .width(0.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = gradeCountText(gradeCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

/** Where the numbers will be, while there is no partial grade. */
@Composable
internal fun WeightedSummaryNoStats(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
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

@Preview(widthDp = 160)
@Composable
private fun WeightedSummaryStatsPreview() = AppTheme {
    Surface {
        WeightedSummaryStats(
            summary = WeightedGradeSummary("2+", "87.65 %", "37.55", "40.25", 0.8765),
            gradeCount = 2,
            barColor = MaterialTheme.colorScheme.primary,
        )
    }
}

@Preview(widthDp = 160)
@Composable
private fun WeightedSummaryNoStatsPreview() = AppTheme {
    Surface {
        WeightedSummaryNoStats()
    }
}
