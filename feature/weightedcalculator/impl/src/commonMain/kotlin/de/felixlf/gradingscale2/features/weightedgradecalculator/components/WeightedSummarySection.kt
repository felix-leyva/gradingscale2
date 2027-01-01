package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_list_label_title
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.WeightCalculatorUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * The result, the title of the partial grades and, while there are none, the placeholder with its button.
 *
 * @param scaleName the title of the result card; null for the general one, where the scale is named above it.
 * @param countText how many partial grades there are; null while there are none.
 */
@Composable
internal fun WeightedSummarySection(
    uiState: WeightCalculatorUIState,
    scaleName: String?,
    countText: String?,
    onAddGrade: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        WeightedHeroSummaryCard(
            weightedGradeSummary = uiState.weightedGradeSummary,
            weightedGrades = uiState.weightedGrades,
            totalWeight = uiState.totalWeight,
            scaleName = scaleName,
            modifier = Modifier.coachMarkAnchor(CoachMarkTarget.WeightedResult),
        )
        PartialGradesTitle(countText = countText)
        if (uiState.weightedGrades.isEmpty()) {
            EmptyWeightedGradesPlaceholder(
                onAddGrade = onAddGrade,
                enabled = uiState.selectedGradeScale != null,
                buttonModifier = Modifier.coachMarkAnchor(CoachMarkTarget.WeightedAddGrade),
            )
        }
    }
}

/** The count takes its own line where the two do not fit: beside large text it got what the heading left (#451). */
@Composable
private fun PartialGradesTitle(countText: String?) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.weighted_grade_list_label_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            // The least room between the two on one line.
            modifier = Modifier.padding(end = 8.dp),
        )
        if (countText != null) {
            Text(
                text = countText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun WeightedSummarySectionPreview() = WeightedSummarySectionPreview(weightedCalculatorPreviewState())

@Preview(widthDp = 360)
@Composable
private fun WeightedSummarySectionEmptyPreview() =
    WeightedSummarySectionPreview(weightedCalculatorPreviewState(grades = persistentListOf()))

@Composable
private fun WeightedSummarySectionPreview(uiState: WeightCalculatorUIState) = AppTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        WeightedSummarySection(
            uiState = uiState,
            scaleName = uiState.selectedGradeScale?.gradeScaleName,
            countText = uiState.weightedGrades.size.takeIf { it > 0 }?.let { gradeCountText(it) },
            onAddGrade = {},
        )
    }
}
