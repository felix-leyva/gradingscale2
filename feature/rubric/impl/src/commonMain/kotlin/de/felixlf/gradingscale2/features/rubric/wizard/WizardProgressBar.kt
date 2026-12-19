package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStepState
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.state
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList

/** Phone only: five 4 dp segments, filled up to and including the current step (design). */
@Composable
internal fun WizardProgressBar(
    stepStates: ImmutableList<WizardStepState>,
    modifier: Modifier = Modifier,
) {
    val currentNumber = stepStates.firstOrNull { it.isCurrent }?.number ?: 1
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
            .clearAndSetSemantics {
                progressBarRangeInfo = ProgressBarRangeInfo(currentNumber.toFloat(), 1f..stepStates.size.toFloat(), stepStates.size - 2)
            },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        stepStates.forEach { stepState ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (stepState.isDone || stepState.isCurrent) colorScheme.primary else colorScheme.outlineVariant),
            )
        }
    }
}

@Composable
private fun WizardProgressBarPreview(darkTheme: Boolean, step: WizardStep) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        WizardProgressBar(stepStates = state(step).stepStates)
    }
}

@Preview(widthDp = 390)
@Composable
private fun WizardProgressBarLightPreview() = WizardProgressBarPreview(darkTheme = false, step = WizardStep.Criteria)

@Preview(widthDp = 390)
@Composable
private fun WizardProgressBarDarkPreview() = WizardProgressBarPreview(darkTheme = true, step = WizardStep.Review)
