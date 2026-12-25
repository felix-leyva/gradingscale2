package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_sheet_subtitle
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareOverlay
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import org.jetbrains.compose.resources.stringResource

/**
 * Stateless wizard: phone or desktop scaffold plus the leave sheet / dialog, the phone scale sheet and the pie
 * overlay. The weights modal needs Koin and is hosted by [CreateRubricScreen]. [snackbarHostState] is the app's single one.
 */
@Composable
internal fun CreateRubricContent(
    uiState: CreateRubricUIState,
    layout: CriteriaTreeLayout,
    overlay: WizardOverlay?,
    onCommand: (CreateRubricCommand) -> Unit,
    onOverlayChange: (WizardOverlay?) -> Unit,
    modifier: Modifier = Modifier,
    focusRequest: DescriptorCell? = null,
    onFocusRequestHandled: () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    Box(modifier = modifier.fillMaxSize()) {
        val body: @Composable (Modifier, Boolean) -> Unit = { bodyModifier, hasAside ->
            Box(modifier = Modifier.fillMaxSize()) {
                WizardStepBody(
                    uiState = uiState,
                    layout = layout,
                    hasAside = hasAside,
                    overlay = overlay,
                    onCommand = onCommand,
                    onOverlayChange = onOverlayChange,
                    snackbarHostState = snackbarHostState,
                    // The desktop's slot has a fixed size, which the Box does not pass on.
                    modifier = if (isDesktop) bodyModifier.fillMaxSize() else bodyModifier,
                    focusRequest = focusRequest,
                    onFocusRequestHandled = onFocusRequestHandled,
                )
                WizardSnackbarHost(layout, snackbarHostState, Modifier.align(Alignment.BottomStart))
            }
        }
        if (isDesktop) {
            DesktopWizardScaffold(uiState = uiState, onCommand = onCommand, body = body)
        } else {
            PhoneWizardScaffold(uiState = uiState, onCommand = onCommand) { bodyModifier -> body(bodyModifier, false) }
        }
        WizardDialogs(uiState = uiState, isDesktop = isDesktop, overlay = overlay, onCommand = onCommand, onOverlayChange = onOverlayChange)
    }
}

@Composable
private fun WizardDialogs(
    uiState: CreateRubricUIState,
    isDesktop: Boolean,
    overlay: WizardOverlay?,
    onCommand: (CreateRubricCommand) -> Unit,
    onOverlayChange: (WizardOverlay?) -> Unit,
) {
    if (uiState.isLeaveDialogOpen) {
        val onSaveDraft = { onCommand(CreateRubricCommand.SaveDraft) }
        val onKeepEditing = { onCommand(CreateRubricCommand.KeepEditing) }
        val onDiscard = { onCommand(CreateRubricCommand.Discard) }
        if (isDesktop) {
            LeaveWizardDialog(uiState.leaveDialogTitleName, uiState.canSaveDraft, onSaveDraft, onKeepEditing, onDiscard)
        } else {
            LeaveWizardSheet(uiState.leaveDialogTitleName, uiState.canSaveDraft, onSaveDraft, onKeepEditing, onDiscard)
        }
    }
    when (overlay) {
        WizardOverlay.ScalePicker -> if (!isDesktop && uiState.step == WizardStep.Basics) {
            GradeScaleSheet(
                gradeScales = uiState.gradeScales,
                selectedId = uiState.gradeScale?.id,
                subtitle = stringResource(Res.string.rubric_wizard_scale_sheet_subtitle),
                onSelect = { onCommand(CreateRubricCommand.SelectGradeScale(it)) },
                onDismiss = { onOverlayChange(null) },
            )
        }

        WizardOverlay.SharePie -> GradeShareOverlay(
            criteria = uiState.criteria,
            onDismiss = { onOverlayChange(null) },
            layout = if (isDesktop) CriteriaTreeLayout.Desktop else CriteriaTreeLayout.Phone,
        )

        is WizardOverlay.Weights, null -> Unit
    }
}

@FormFactorPreviews
@Composable
private fun CreateRubricContentPreview() = AppTheme(darkTheme = false) {
    CreateRubricContent(
        uiState = WizardPreviewData.state(WizardStep.Criteria),
        layout = currentCriteriaTreeLayout(),
        overlay = null,
        onCommand = {},
        onOverlayChange = {},
    )
}

@FormFactorPreviews
@Composable
private fun CreateRubricContentReviewDarkPreview() = AppTheme(darkTheme = true) {
    CreateRubricContent(
        uiState = WizardPreviewData.state(WizardStep.Review),
        layout = currentCriteriaTreeLayout(),
        overlay = null,
        onCommand = {},
        onOverlayChange = {},
    )
}
