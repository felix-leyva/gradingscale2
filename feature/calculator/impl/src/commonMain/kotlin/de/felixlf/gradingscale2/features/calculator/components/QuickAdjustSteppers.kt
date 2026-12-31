package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.calculator_quick_adjust
import org.jetbrains.compose.resources.stringResource
import de.felixlf.gradingscale2.utils.localizedDecimals

private val CHIP_SPACING = 6.dp

/**
 * Stepper buttons (-1.0, -0.5, +0.5, +1.0) allowing rapid score adjustments during grading.
 * They wrap to new lines, because a `Row` squeezes the last chip when the card is narrow.
 */
@Composable
internal fun QuickAdjustSteppers(
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrementOne: () -> Unit,
    onDecrementHalf: () -> Unit,
    onIncrementHalf: () -> Unit,
    onIncrementOne: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.calculator_quick_adjust),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // As wide as one line of all four: it moves below the label before its pairs wrap beside it.
        FlowRow(modifier = Modifier.width(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(CHIP_SPACING)) {
            ChipPair {
                StepChip("-1.0", canDecrement, onDecrementOne)
                StepChip("-0.5", canDecrement, onDecrementHalf)
            }
            ChipPair {
                StepChip("+0.5", canIncrement, onIncrementHalf)
                StepChip("+1.0", canIncrement, onIncrementOne)
            }
        }
    }
}

/** Wraps as a whole, so a narrow card shows two lines of two instead of one button alone (#289). */
@Composable
private fun ChipPair(chips: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(CHIP_SPACING)) { chips() }
}

@Composable
private fun StepChip(step: String, enabled: Boolean, onClick: () -> Unit) {
    AssistChip(onClick = onClick, label = { Text(step.localizedDecimals()) }, enabled = enabled)
}

@Preview
@Composable
private fun QuickAdjustSteppersPreview() = AppTheme {
    QuickAdjustSteppers(
        canDecrement = true,
        canIncrement = true,
        onDecrementOne = {},
        onDecrementHalf = {},
        onIncrementHalf = {},
        onIncrementOne = {},
    )
}

@Preview(widthDp = 300)
@Composable
private fun QuickAdjustSteppersNarrowPreview() = QuickAdjustSteppersPreview()
