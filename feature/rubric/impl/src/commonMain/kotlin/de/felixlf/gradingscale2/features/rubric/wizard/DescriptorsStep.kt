package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_list_total
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_desktop_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_desktop_level
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_phone_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_phone_level
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.MinHeightSlotLayout
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorEditor
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTableMode
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTableWidths
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.state
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val PHONE_EDITOR_MIN_HEIGHT = 320.dp

/**
 * Step 4 hosts #17's DescriptorEditor in a bounded slot (it scrolls itself). [focusRequest] is the "Fill in" target the
 * Stateful screen keeps until the editor reports it handled. On phone the slot keeps [PHONE_EDITOR_MIN_HEIGHT] even when
 * the intro grows at large font scales: the whole step scrolls instead (spec §11).
 */
@Composable
internal fun DescriptorsStep(
    uiState: CreateRubricUIState,
    layout: CriteriaTreeLayout,
    onCommand: (CreateRubricCommand) -> Unit,
    modifier: Modifier = Modifier,
    focusRequest: DescriptorCell? = null,
    onFocusRequestHandled: () -> Unit = {},
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    val isGradeMode = uiState.isGradeMode
    val editor: @Composable (Modifier) -> Unit = { editorModifier ->
        DescriptorEditor(
            criteria = uiState.criteria,
            levels = uiState.levels,
            descriptors = uiState.descriptors,
            isEditing = true,
            onEditingChange = {},
            onDescriptorChange = { onCommand(CreateRubricCommand.EditDescriptor(it)) },
            modifier = editorModifier,
            tableMode = DescriptorTableMode.AlwaysEdit,
            layout = layout,
            widths = DescriptorTableWidths.Wizard,
            focusRequest = focusRequest,
            onFocusRequestHandled = onFocusRequestHandled,
        )
    }
    if (isDesktop) {
        Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DescriptorsIntro(isDesktop = true, isGradeMode = isGradeMode)
            editor(Modifier.fillMaxWidth().weight(1f, fill = false))
            Text(
                text = stringResource(Res.string.rubric_descriptors_list_total, uiState.descriptorsWritten, uiState.descriptorTotal),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        MinHeightSlotLayout(
            minSlotHeight = PHONE_EDITOR_MIN_HEIGHT,
            gap = 12.dp,
            header = { DescriptorsIntro(isDesktop = false, isGradeMode = isGradeMode) },
            slot = { editor(Modifier.fillMaxWidth()) },
            modifier = modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun DescriptorsIntro(isDesktop: Boolean, isGradeMode: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(Res.string.rubric_descriptors_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(helpRes(isDesktop = isDesktop, isGradeMode = isGradeMode)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun helpRes(isDesktop: Boolean, isGradeMode: Boolean) = when {
    isDesktop && isGradeMode -> Res.string.rubric_wizard_descriptors_help_desktop_grade
    isDesktop -> Res.string.rubric_wizard_descriptors_help_desktop_level
    isGradeMode -> Res.string.rubric_wizard_descriptors_help_phone_grade
    else -> Res.string.rubric_wizard_descriptors_help_phone_level
}

@Composable
private fun DescriptorsStepPreview(darkTheme: Boolean, uiState: CreateRubricUIState, layout: CriteriaTreeLayout) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            DescriptorsStep(uiState = uiState, layout = layout, onCommand = {}, modifier = Modifier.padding(16.dp))
        }
    }

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun DescriptorsStepPhoneLightPreview() =
    DescriptorsStepPreview(darkTheme = false, uiState = state(WizardStep.Descriptors), layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 1148, heightDp = 900)
@Composable
private fun DescriptorsStepDesktopDarkPreview() =
    DescriptorsStepPreview(darkTheme = true, uiState = state(WizardStep.Descriptors), layout = CriteriaTreeLayout.Desktop)

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun DescriptorsStepPhoneCustomLightPreview() = DescriptorsStepPreview(
    darkTheme = false,
    uiState = state(WizardStep.Descriptors, gradeScale = LevelsPreviewData.kmk, levels = LevelsPreviewData.customDraft(80, 60, 40, 0)),
    layout = CriteriaTreeLayout.Phone,
)

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun DescriptorsStepPhoneHugeFontPreview() =
    DescriptorsStepPreview(darkTheme = false, uiState = state(WizardStep.Descriptors), layout = CriteriaTreeLayout.Phone)
