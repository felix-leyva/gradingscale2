package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.calculator.GradeScaleCalculatorUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.calculator_points_of_total
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import org.jetbrains.compose.resources.stringResource
import de.felixlf.gradingscale2.utils.localizedDecimals

/**
 * Prominent card showcasing the calculated grade result:
 * Grade badge, percentage, earned / total points, and quick adjustment steppers.
 */
@Composable
internal fun HeroResultCard(
    uiState: GradeScaleCalculatorUIState,
    onSetPoints: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    HeroResultCard(
        selectedGradeScaleName = uiState.selectedGradeScaleName,
        gradeName = uiState.gradeName,
        percentageFormattedWithSymbol = uiState.percentageFormattedWithSymbol,
        earnedPointsString = uiState.earnedPointsString,
        totalPointsString = uiState.totalPointsString,
        hasGradeResult = uiState.hasGradeResult,
        currentPercentageVal = uiState.currentPercentageVal,
        canDecrementPoints = uiState.canDecrementPoints,
        canIncrementPoints = uiState.canIncrementPoints,
        onDecrementOne = { onSetPoints(uiState.nextLowerPoints) },
        onDecrementHalf = { onSetPoints(uiState.nextHalfLowerPoints) },
        onIncrementHalf = { onSetPoints(uiState.nextHalfHigherPoints) },
        onIncrementOne = { onSetPoints(uiState.nextHigherPoints) },
        modifier = modifier,
    )
}

@Composable
internal fun HeroResultCard(
    selectedGradeScaleName: String,
    gradeName: String,
    percentageFormattedWithSymbol: String,
    earnedPointsString: String,
    totalPointsString: String,
    hasGradeResult: Boolean,
    currentPercentageVal: Double,
    canDecrementPoints: Boolean,
    canIncrementPoints: Boolean,
    onDecrementOne: () -> Unit,
    onDecrementHalf: () -> Unit,
    onIncrementHalf: () -> Unit,
    onIncrementOne: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header row with scale name
            Text(
                text = selectedGradeScaleName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(20.dp))

            GradeHeadline(
                badge = { GradeBadge(gradeName = gradeName, percentage = currentPercentageVal) },
                percentageText = percentageFormattedWithSymbol.localizedDecimals(),
                pointsText = stringResource(
                    Res.string.calculator_points_of_total,
                    if (hasGradeResult) earnedPointsString.localizedDecimals() else "-",
                    totalPointsString.localizedDecimals(),
                ),
            )

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            // Quick Adjust Steppers for rapid grading
            QuickAdjustSteppers(
                canDecrement = canDecrementPoints,
                canIncrement = canIncrementPoints,
                onDecrementOne = onDecrementOne,
                onDecrementHalf = onDecrementHalf,
                onIncrementHalf = onIncrementHalf,
                onIncrementOne = onIncrementOne,
                modifier = Modifier.coachMarkAnchor(CoachMarkTarget.CalculatorQuickAdjust),
            )
        }
    }
}

@Preview
@Composable
private fun HeroResultCardPreview() = AppTheme {
    HeroResultCard(
        selectedGradeScaleName = "Standard Scale (A-F)",
        gradeName = "B",
        percentageFormattedWithSymbol = "85 %",
        earnedPointsString = "85",
        totalPointsString = "100",
        hasGradeResult = true,
        currentPercentageVal = 0.85,
        canDecrementPoints = true,
        canIncrementPoints = true,
        onDecrementOne = {},
        onDecrementHalf = {},
        onIncrementHalf = {},
        onIncrementOne = {},
    )
}
