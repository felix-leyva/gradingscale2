package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.GradeScaleSelectorDropdown
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

/**
 * The scale dropdown, only where no list pane stands beside the calculator, and the "?". Without a selected scale there is
 * no "?": the fields that its marks explain are not there yet.
 */
@Composable
internal fun CalculatorHeader(
    isListPaneVisible: Boolean,
    items: PersistentList<GradeScaleNameAndId>,
    selectedItemId: String?,
    hasSelectedGradeScale: Boolean,
    onSelectionChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isListPaneVisible) {
        if (hasSelectedGradeScale) {
            Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                CoachMarkHelpButton(CoachMarkScreen.GradeScaleCalculator)
            }
        }
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradeScaleSelectorDropdown(
                items = items,
                selectedItemId = selectedItemId,
                onSelectionChange = onSelectionChange,
                modifier = Modifier.weight(1f),
            )
            if (hasSelectedGradeScale) {
                Spacer(modifier = Modifier.width(4.dp))
                CoachMarkHelpButton(CoachMarkScreen.GradeScaleCalculator)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Preview(widthDp = 400)
@Composable
private fun CalculatorHeaderPhonePreview() = CalculatorHeaderPreview(isListPaneVisible = false)

@Preview(widthDp = 700)
@Composable
private fun CalculatorHeaderWidePreview() = CalculatorHeaderPreview(isListPaneVisible = true)

@Composable
private fun CalculatorHeaderPreview(isListPaneVisible: Boolean) = AppTheme {
    CalculatorHeader(
        isListPaneVisible = isListPaneVisible,
        items = persistentListOf(GradeScaleNameAndId(name = "Standard (A-F)", id = "1")),
        selectedItemId = "1",
        hasSelectedGradeScale = true,
        onSelectionChange = {},
    )
}
