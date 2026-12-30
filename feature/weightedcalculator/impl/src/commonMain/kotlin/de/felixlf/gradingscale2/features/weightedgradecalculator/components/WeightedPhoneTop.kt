package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.WeightCalculatorUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.GradeScaleSelectorRow
import de.felixlf.gradingscale2.uicomponents.SettingsButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import kotlinx.collections.immutable.toPersistentList

/**
 * All that stands above the partial grades where no list pane shows. It is one item of the lazy list, because what a lazy
 * list has scrolled away is gone, and a help mark cannot scroll to it: while the "?" shows, everything it explains is there.
 */
@Composable
internal fun WeightedPhoneTop(
    uiState: WeightCalculatorUIState,
    onSelectGradeScale: (String?) -> Unit,
    onAddGrade: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        GradeScaleSelectorRow(
            items = uiState.gradeScaleNameAndIds.toPersistentList(),
            selectedItemId = uiState.selectedGradeScale?.id,
            onSelectionChange = onSelectGradeScale,
            selectorModifier = Modifier.coachMarkAnchor(CoachMarkTarget.WeightedGradeScale),
        ) {
            CoachMarkHelpButton(CoachMarkScreen.WeightedGradeCalculator)
            onOpenSettings?.let { SettingsButton(onClick = it) }
        }
        WeightedSummarySection(
            uiState = uiState,
            scaleName = uiState.selectedGradeScale?.gradeScaleName,
            countText = uiState.weightedGrades.size.takeIf { it > 0 }?.let { gradeCountText(it) },
            onAddGrade = onAddGrade,
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun WeightedPhoneTopPreview() = AppTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        WeightedPhoneTop(
            uiState = weightedCalculatorPreviewState(),
            onSelectGradeScale = {},
            onAddGrade = {},
            onOpenSettings = {},
        )
    }
}
