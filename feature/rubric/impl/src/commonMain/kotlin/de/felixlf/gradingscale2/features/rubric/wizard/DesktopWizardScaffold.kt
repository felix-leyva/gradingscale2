package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_save_draft
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.EditingTitleButton
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.belowEditingTopBar
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop: header with "Save as draft", [rail | main | aside] and the end-aligned footer. The aside is hidden on
 * Descriptors and below [DesktopWizardWidths.THREE_PANE_MIN] window width; [body] gets `hasAside` to move its content inline.
 */
@Composable
internal fun DesktopWizardScaffold(
    uiState: CreateRubricUIState,
    onCommand: (CreateRubricCommand) -> Unit,
    modifier: Modifier = Modifier,
    body: @Composable (modifier: Modifier, hasAside: Boolean) -> Unit,
) {
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        WizardHeader(
            step = uiState.step,
            layout = CriteriaTreeLayout.Desktop,
            onClose = { onCommand(CreateRubricCommand.RequestClose) },
        ) {
            if (uiState.canSaveDraft) {
                EditingTitleButton(
                    text = stringResource(Res.string.rubric_wizard_save_draft),
                    onClick = { onCommand(CreateRubricCommand.SaveDraft) },
                    isFilled = false,
                )
            }
        }
        val showsAside = uiState.step != WizardStep.Descriptors
        // Window width, not BoxWithConstraints (no subcomposition, compose-ui-previews §4.3): these routes hide the
        // navigation suite, so the wizard spans the window; WizardDesktopRow applies the same threshold to its own
        // constraints, which can only be narrower by the scaffold insets.
        val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
        val hasAside = showsAside && windowWidth >= DesktopWizardWidths.THREE_PANE_MIN
        WizardDesktopRow(
            showsAside = hasAside,
            rail = { WizardStepRail(stepStates = uiState.stepStates, onStepClick = { onCommand(CreateRubricCommand.GoToStep(it)) }) },
            main = { body(Modifier, hasAside) },
            aside = { WizardPreviewAside(uiState = uiState) },
            modifier = Modifier.weight(1f).fillMaxWidth().belowEditingTopBar(),
        )
        WizardFooter(
            step = uiState.step,
            canProceed = uiState.canProceed,
            isDesktop = true,
            onBack = { onCommand(CreateRubricCommand.Back) },
            onNext = { onCommand(CreateRubricCommand.Next) },
            modifier = Modifier.belowEditingTopBar(),
        )
    }
}

@Composable
private fun DesktopWizardScaffoldPreview(darkTheme: Boolean, step: WizardStep) = AppTheme(darkTheme = darkTheme) {
    DesktopWizardScaffold(uiState = WizardPreviewData.state(step), onCommand = {}) { bodyModifier, hasAside ->
        Text(text = "Step body · aside shown: $hasAside", modifier = bodyModifier)
    }
}

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun DesktopWizardScaffoldLightPreview() = DesktopWizardScaffoldPreview(darkTheme = false, step = WizardStep.Criteria)

@Preview(widthDp = 1000, heightDp = 800)
@Composable
private fun DesktopWizardScaffoldNoAsideDarkPreview() = DesktopWizardScaffoldPreview(darkTheme = true, step = WizardStep.Review)
