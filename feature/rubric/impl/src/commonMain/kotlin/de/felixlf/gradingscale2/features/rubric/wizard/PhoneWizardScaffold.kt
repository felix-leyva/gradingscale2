package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.belowEditingTopBar

/** Phone: header, 5-segment progress, the step body in a bounded slot (16 dp padding) and the footer. */
@Composable
internal fun PhoneWizardScaffold(
    uiState: CreateRubricUIState,
    onCommand: (CreateRubricCommand) -> Unit,
    modifier: Modifier = Modifier,
    body: @Composable (Modifier) -> Unit,
) {
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        WizardHeader(
            step = uiState.step,
            layout = CriteriaTreeLayout.Phone,
            onClose = { onCommand(CreateRubricCommand.RequestClose) },
        )
        Column(modifier = Modifier.weight(1f).belowEditingTopBar()) {
            WizardProgressBar(stepStates = uiState.stepStates)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                body(Modifier.padding(16.dp))
            }
            WizardFooter(
                step = uiState.step,
                canProceed = uiState.canProceed,
                isDesktop = false,
                onBack = { onCommand(CreateRubricCommand.Back) },
                onNext = { onCommand(CreateRubricCommand.Next) },
            )
        }
    }
}

@Composable
private fun PhoneWizardScaffoldPreview(darkTheme: Boolean, step: WizardStep) = AppTheme(darkTheme = darkTheme) {
    PhoneWizardScaffold(uiState = WizardPreviewData.state(step), onCommand = {}) { bodyModifier ->
        Text(text = "Step body", modifier = bodyModifier)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun PhoneWizardScaffoldLightPreview() = PhoneWizardScaffoldPreview(darkTheme = false, step = WizardStep.Basics)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun PhoneWizardScaffoldDarkPreview() = PhoneWizardScaffoldPreview(darkTheme = true, step = WizardStep.Review)
