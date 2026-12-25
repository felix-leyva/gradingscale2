package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsStep
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * The current step's content, shared by both scaffolds. [hasAside] = the desktop preview aside is visible; without it
 * the tree offers its pie button and Review shows the pie inline (OQ-5).
 */
@Composable
internal fun WizardStepBody(
    uiState: CreateRubricUIState,
    layout: CriteriaTreeLayout,
    hasAside: Boolean,
    overlay: WizardOverlay?,
    onCommand: (CreateRubricCommand) -> Unit,
    onOverlayChange: (WizardOverlay?) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    focusRequest: DescriptorCell? = null,
    onFocusRequestHandled: () -> Unit = {},
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    when (uiState.step) {
        WizardStep.Basics -> BasicsStep(
            uiState = uiState,
            isDesktop = isDesktop,
            isScalePickerOpen = overlay == WizardOverlay.ScalePicker,
            onCommand = onCommand,
            onScalePickerChange = { open -> onOverlayChange(WizardOverlay.ScalePicker.takeIf { open }) },
            modifier = modifier,
        )

        WizardStep.Criteria -> CriteriaStep(
            criteria = uiState.criteria,
            layout = layout,
            showsPieButton = !hasAside,
            onCommand = onCommand,
            onWeightClick = { onOverlayChange(WizardOverlay.Weights(it)) },
            onPieClick = { onOverlayChange(WizardOverlay.SharePie) },
            snackbarHostState = snackbarHostState,
            modifier = modifier,
        )

        WizardStep.Levels -> uiState.gradeScale?.let { scale ->
            LevelsStep(
                gradeScale = scale,
                draft = uiState.levelsDraft,
                onDraftChange = { onCommand(CreateRubricCommand.UpdateLevels(it)) },
                modifier = modifier.fillMaxSize(),
            )
        } ?: Column(modifier = modifier) {}

        WizardStep.Descriptors -> DescriptorsStep(
            uiState = uiState,
            layout = layout,
            onCommand = onCommand,
            modifier = modifier,
            focusRequest = focusRequest,
            onFocusRequestHandled = onFocusRequestHandled,
        )

        WizardStep.Review -> ReviewStep(
            uiState = uiState,
            showsTable = isDesktop,
            showsInlineShare = !hasAside,
            onCommand = onCommand,
            modifier = modifier,
        )
    }
}

@Composable
private fun WizardStepBodyPreview(darkTheme: Boolean, step: WizardStep, layout: CriteriaTreeLayout) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        WizardStepBody(
            uiState = WizardPreviewData.state(step),
            layout = layout,
            hasAside = false,
            overlay = null,
            onCommand = {},
            onOverlayChange = {},
            snackbarHostState = remember { SnackbarHostState() },
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun WizardStepBodyBasicsLightPreview() = WizardStepBodyPreview(
    darkTheme = false,
    step = WizardStep.Basics,
    layout = CriteriaTreeLayout.Phone,
)

@Preview(widthDp = 632, heightDp = 900)
@Composable
private fun WizardStepBodyReviewDarkPreview() = WizardStepBodyPreview(
    darkTheme = true,
    step = WizardStep.Review,
    layout = CriteriaTreeLayout.Desktop,
)
