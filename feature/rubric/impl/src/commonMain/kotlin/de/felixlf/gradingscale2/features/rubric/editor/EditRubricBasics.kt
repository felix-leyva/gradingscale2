package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_locked
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_name_label
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.features.rubric.components.ScaleDeletedMessage
import de.felixlf.gradingscale2.features.rubric.wizard.GradeScaleField
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextField
import de.felixlf.gradingscale2.uicomponents.rubric.ExampleRubricNotice
import org.jetbrains.compose.resources.stringResource

/**
 * Name (marked, never blocking, when blank: screen 46), for an example the notice that it is not official (#350), and
 * grading scale with its lock (AC-9). Phone opens the scale sheet through [EditRubricCallbacks.onScalePickerChange]; desktop
 * shows the dropdown ([showsMenu]). Why the scale is locked is said once: the message about a deleted scale says it too, and
 * offers to restore the scale.
 */
@Composable
internal fun EditRubricBasics(
    uiState: EditRubricUIState,
    showsMenu: Boolean,
    isScalePickerOpen: Boolean,
    callbacks: EditRubricCallbacks,
    modifier: Modifier = Modifier,
) {
    val lockedNote = if (uiState.isGradeScaleDeleted) null else stringResource(Res.string.rubric_editor_scale_locked)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (uiState.isGradeScaleDeleted) {
            val restoredName = restoredScaleNameOf(uiState.name)
            ScaleDeletedMessage(
                isScaleLocked = uiState.isScaleLocked,
                onRestore = { callbacks.onCommand(EditRubricCommand.RestoreScale(restoredName)) }.takeIf { uiState.canRestoreScale },
                isRestoreEnabled = !uiState.isBusy,
            )
        }
        LabeledTextField(
            value = uiState.name,
            onValueChange = { callbacks.onCommand(EditRubricCommand.SetName(it)) },
            label = stringResource(Res.string.rubric_wizard_name_label),
            missingPlaceholder = stringResource(Res.string.rubric_criteria_name_missing),
        )
        if (uiState.isExample) ExampleRubricNotice()
        GradeScaleField(
            gradeScales = uiState.gradeScales,
            selected = uiState.gradeScale,
            isExpanded = isScalePickerOpen,
            showsMenu = showsMenu,
            onExpandedChange = callbacks.onScalePickerChange,
            onSelect = { callbacks.onCommand(EditRubricCommand.SelectGradeScale(it)) },
            isLocked = uiState.isScaleLocked,
            lockedNote = lockedNote,
            enabled = uiState.canChangeScale,
        )
    }
}

@Composable
private fun EditRubricBasicsPreview(darkTheme: Boolean, uiState: EditRubricUIState, showsMenu: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        EditRubricBasics(
            uiState = uiState,
            showsMenu = showsMenu,
            isScalePickerOpen = false,
            callbacks = EditRubricCallbacks(),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun EditRubricBasicsLockedLightPreview() =
    EditRubricBasicsPreview(darkTheme = false, uiState = EditRubricPreviewData.state(isInUse = true), showsMenu = false)

@Preview(widthDp = 390)
@Composable
private fun EditRubricBasicsNameMissingDarkPreview() =
    EditRubricBasicsPreview(darkTheme = true, uiState = EditRubricPreviewData.state(name = ""), showsMenu = false)

@Preview(widthDp = 390)
@Composable
private fun EditRubricBasicsExampleLightPreview() =
    EditRubricBasicsPreview(darkTheme = false, uiState = EditRubricPreviewData.example(), showsMenu = false)

@Preview(widthDp = 440)
@Composable
private fun EditRubricBasicsExampleDarkPreview() =
    EditRubricBasicsPreview(darkTheme = true, uiState = EditRubricPreviewData.example(), showsMenu = true)

@Preview(widthDp = 440)
@Composable
private fun EditRubricBasicsDesktopScaleDeletedLightPreview() =
    EditRubricBasicsPreview(darkTheme = false, uiState = EditRubricPreviewData.scaleDeleted(isInUse = true), showsMenu = true)

@Preview(widthDp = 390)
@Composable
private fun EditRubricBasicsRestorableLightPreview() = EditRubricBasicsPreview(
    darkTheme = false,
    uiState = EditRubricPreviewData.scaleDeleted(isInUse = true, isRestorable = true),
    showsMenu = false,
)

@Preview(widthDp = 390)
@Composable
private fun EditRubricBasicsRestorableDarkPreview() = EditRubricBasicsPreview(
    darkTheme = true,
    uiState = EditRubricPreviewData.scaleDeleted(isInUse = false, isRestorable = true),
    showsMenu = false,
)
