package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import de.felixlf.gradingscale2.core.ui.resources.destinations_menu_weighted_grade_calculator
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_add_grade
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_count_and_weight
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.WeightCalculatorUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.SettingsButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

/** All that stands above the partial grades beside the list pane; one item of the grid for the reason of [WeightedPhoneTop]. */
@Composable
internal fun WeightedWideTop(
    uiState: WeightCalculatorUIState,
    onAddGrade: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TitleRow(uiState = uiState, onAddGrade = onAddGrade, onOpenSettings = onOpenSettings)
        WeightedSummarySection(
            uiState = uiState,
            scaleName = null,
            countText = uiState.weightedGrades.size.takeIf { it > 0 }?.let { count ->
                stringResource(
                    Res.string.weighted_calculator_count_and_weight,
                    gradeCountText(count),
                    uiState.totalWeightText.localizedDecimals(),
                )
            },
            onAddGrade = onAddGrade,
        )
    }
}

@Composable
private fun TitleRow(uiState: WeightCalculatorUIState, onAddGrade: () -> Unit, onOpenSettings: (() -> Unit)?) {
    TitleWithActions(
        title = { Title(scaleName = uiState.selectedGradeScale?.gradeScaleName) },
        actions = { TitleActions(uiState = uiState, onAddGrade = onAddGrade, onOpenSettings = onOpenSettings) },
    )
}

@Composable
private fun Title(scaleName: String?) {
    Column {
        Text(
            text = stringResource(Res.string.destinations_menu_weighted_grade_calculator),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        scaleName?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun TitleActions(uiState: WeightCalculatorUIState, onAddGrade: () -> Unit, onOpenSettings: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CoachMarkHelpButton(CoachMarkScreen.WeightedGradeCalculator)
        onOpenSettings?.let { SettingsButton(onClick = it) }
        if (uiState.selectedGradeScale != null) {
            Spacer(modifier = Modifier.width(8.dp))
            AddGradeButton(onClick = onAddGrade, isExplained = uiState.weightedGrades.isNotEmpty())
        }
    }
}

/** [isExplained] is off while the placeholder shows: then its button has the help mark. */
@Composable
private fun AddGradeButton(onClick: () -> Unit, isExplained: Boolean) {
    FilledTonalButton(
        onClick = onClick,
        modifier = if (isExplained) Modifier.coachMarkAnchor(CoachMarkTarget.WeightedAddGrade) else Modifier,
        shape = RoundedCornerShape(12.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(Res.string.weighted_calculator_add_grade))
    }
}

@Preview(widthDp = 800)
@Preview(widthDp = 536, fontScale = 2f)
@Composable
private fun WeightedWideTopPreview() = AppTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        WeightedWideTop(uiState = weightedCalculatorPreviewState(), onAddGrade = {}, onOpenSettings = {})
    }
}
