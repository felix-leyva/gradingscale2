package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

@Composable
internal fun CriterionRowControls(
    criterionName: String,
    weight: Double,
    metrics: CriteriaTreeMetrics,
    onWeightClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(metrics.horizontalGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CriterionWeightButton(
            criterionName = criterionName,
            weight = weight,
            baseMinWidth = metrics.weightButtonMinWidth,
            onClick = onWeightClick,
        )
        CriterionDeleteButton(
            criterionName = criterionName,
            width = metrics.deleteButtonWidth,
            onClick = onDeleteClick,
        )
    }
}

@Preview
@Composable
private fun CriterionRowControlsLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriterionRowControls(
            criterionName = "Vocabulary",
            weight = 0.3,
            metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Phone),
            onWeightClick = {},
            onDeleteClick = {},
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Preview
@Composable
private fun CriterionRowControlsDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriterionRowControls(
            criterionName = "Grammar",
            weight = 1.0 / 3.0,
            metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Desktop),
            onWeightClick = {},
            onDeleteClick = {},
            modifier = Modifier.padding(8.dp),
        )
    }
}
