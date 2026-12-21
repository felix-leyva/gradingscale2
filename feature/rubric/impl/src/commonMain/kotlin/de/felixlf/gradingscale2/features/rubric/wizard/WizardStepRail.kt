package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_step_current
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_step_done
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStepState
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.state
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.38f

/** Desktop step rail: 52 dp pills, 32 dp numbered dots; done = check on primary, current = warningContainer pill (design amber). */
@Composable
internal fun WizardStepRail(
    stepStates: ImmutableList<WizardStepState>,
    onStepClick: (WizardStep) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        stepStates.forEach { stepState ->
            StepPill(stepState = stepState, onClick = { onStepClick(stepState.step) })
        }
    }
}

@Composable
private fun StepPill(stepState: WizardStepState, onClick: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val doneDescription = stringResource(Res.string.rubric_wizard_step_done)
    val currentDescription = stringResource(Res.string.rubric_wizard_step_current)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (stepState.isCurrent) rubricColors.warningContainer else Color.Transparent)
            .clickable(enabled = stepState.isEnabled && !stepState.isCurrent, role = Role.Tab, onClick = onClick)
            .alpha(if (stepState.isEnabled) 1f else DISABLED_ALPHA)
            .semantics {
                selected = stepState.isCurrent
                when {
                    stepState.isCurrent -> stateDescription = currentDescription
                    stepState.isDone -> stateDescription = doneDescription
                }
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StepDot(stepState = stepState)
        Text(
            text = stringResource(stepState.step.labelRes),
            style = MaterialTheme.typography.bodyLarge,
            color = if (stepState.isCurrent) rubricColors.onWarningContainer else colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun StepDot(stepState: WizardStepState) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val background = when {
        stepState.isCurrent -> rubricColors.onWarningContainer
        stepState.isDone -> colorScheme.primary
        else -> colorScheme.surfaceContainerHighest
    }
    val content = when {
        stepState.isCurrent -> rubricColors.warningContainer
        stepState.isDone -> colorScheme.onPrimary
        else -> colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier.size(32.dp).clip(CircleShape).background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (stepState.isDone) {
            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        } else {
            Text(text = stepState.number.toString(), style = MaterialTheme.typography.labelLarge, color = content)
        }
    }
}

@Composable
private fun WizardStepRailPreview(darkTheme: Boolean, step: WizardStep) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        WizardStepRail(stepStates = state(step).stepStates, onStepClick = {}, modifier = Modifier.width(220.dp).padding(8.dp))
    }
}

@Preview
@Composable
private fun WizardStepRailBasicsLightPreview() = WizardStepRailPreview(darkTheme = false, step = WizardStep.Basics)

@Preview
@Composable
private fun WizardStepRailReviewDarkPreview() = WizardStepRailPreview(darkTheme = true, step = WizardStep.Review)

@Preview(fontScale = 2f)
@Composable
private fun WizardStepRailHugeFontPreview() = WizardStepRailPreview(darkTheme = false, step = WizardStep.Levels)
