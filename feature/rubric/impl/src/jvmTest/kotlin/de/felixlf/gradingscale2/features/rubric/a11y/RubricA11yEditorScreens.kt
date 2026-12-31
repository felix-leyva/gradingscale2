package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorPreviewData
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorSheetContent
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTable
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTableMode
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareDialogContent
import de.felixlf.gradingscale2.features.rubric.components.share.GradeSharePreviewData
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareSelection
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareSheetContent
import de.felixlf.gradingscale2.features.rubric.editor.DeleteCriterionContent
import de.felixlf.gradingscale2.features.rubric.editor.DeleteRubricContent
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricCallbacks
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricContent
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricPreviewData
import de.felixlf.gradingscale2.features.rubric.editor.deleteCriterionBody
import de.felixlf.gradingscale2.features.rubric.editor.deleteCriterionTitle
import de.felixlf.gradingscale2.features.rubric.weights.WeightsEditorBody
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData

private val shareSelection = GradeShareSelection.resolve(GradeSharePreviewData.oralExam, "structure")

/** Editor phone/desktop (default, in use, name missing, descriptors), delete confirmations, weights, share, descriptors. */
internal fun rubricA11yEditorScreens(): List<RubricA11yScreen> = editorScreens() + weightsScreens() + shareAndDescriptorScreens()

private fun editorScreens(): List<RubricA11yScreen> = listOf(
    RubricA11yScreen.phone("editor-phone-default") { EditorScreen(EditRubricPreviewData.state(), CriteriaTreeLayout.Phone) },
    RubricA11yScreen.phone("editor-phone-in-use") { EditorScreen(EditRubricPreviewData.state(isInUse = true), CriteriaTreeLayout.Phone) },
    RubricA11yScreen.phone("editor-phone-name-missing") {
        EditorScreen(EditRubricPreviewData.state(name = "", isInUse = true), CriteriaTreeLayout.Phone)
    },
    RubricA11yScreen.phone("editor-phone-scale-deleted") {
        EditorScreen(EditRubricPreviewData.scaleDeleted(isInUse = false), CriteriaTreeLayout.Phone)
    },
    RubricA11yScreen.phone("editor-phone-scale-deleted-locked") {
        EditorScreen(EditRubricPreviewData.scaleDeleted(isInUse = true), CriteriaTreeLayout.Phone)
    },
    RubricA11yScreen.phone("editor-phone-descriptors") {
        EditorScreen(EditRubricPreviewData.state(), CriteriaTreeLayout.Phone, isDescriptorMode = true)
    },
    RubricA11yScreen.desktop("editor-desktop-default") { EditorScreen(EditRubricPreviewData.state(), CriteriaTreeLayout.Desktop) },
    RubricA11yScreen.desktop("editor-desktop-in-use") {
        EditorScreen(EditRubricPreviewData.customLevelsInUse(), CriteriaTreeLayout.Desktop)
    },
    RubricA11yScreen.phone("editor-delete-sheet", RubricA11yFrame.PhoneSheet) { DeleteScreen(CriteriaTreeLayout.Phone) },
    RubricA11yScreen.desktop("editor-delete-dialog", RubricA11yFrame.DesktopDialog(maxWidthDp = 440)) {
        DeleteScreen(CriteriaTreeLayout.Desktop)
    },
) + listOf("question" to 0, "in-use" to 3).flatMap { (stateName, evaluationCount) ->
    listOf(
        RubricA11yScreen.phone("editor-delete-rubric-sheet-$stateName", RubricA11yFrame.PhoneSheet) {
            DeleteRubricScreen(evaluationCount, CriteriaTreeLayout.Phone)
        },
        RubricA11yScreen.desktop("editor-delete-rubric-dialog-$stateName", RubricA11yFrame.DesktopDialog(maxWidthDp = 440)) {
            DeleteRubricScreen(evaluationCount, CriteriaTreeLayout.Desktop)
        },
    )
}

private fun weightsScreens(): List<RubricA11yScreen> = listOf(
    "normal" to RubricA11yWeightsStates.normal,
    "too-high" to RubricA11yWeightsStates.tooHigh,
    "sole-unlocked" to RubricA11yWeightsStates.soleUnlocked,
    "in-use" to RubricA11yWeightsStates.inUse,
).flatMap { (stateName, uiState) ->
    listOf(
        RubricA11yScreen.phone("weights-sheet-$stateName", RubricA11yFrame.PhoneSheet) {
            WeightsEditorBody(
                uiState = uiState,
                layout = CriteriaTreeLayout.Phone,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            )
        },
        RubricA11yScreen.desktop("weights-dialog-$stateName", RubricA11yFrame.DesktopDialog(maxWidthDp = 880)) {
            WeightsDialogBody(uiState)
        },
    )
}

private fun shareAndDescriptorScreens(): List<RubricA11yScreen> = listOf(
    RubricA11yScreen.phone("share-sheet", RubricA11yFrame.PhoneSheet) {
        GradeShareSheetContent(breakdown = GradeSharePreviewData.oralExam, selection = shareSelection)
    },
    RubricA11yScreen.desktop("share-dialog") {
        GradeShareDialogContent(breakdown = GradeSharePreviewData.oralExam, selection = shareSelection, modifier = Modifier.padding(24.dp))
    },
    RubricA11yScreen.phone("descriptor-sheet", RubricA11yFrame.PhoneSheet) {
        val model = DescriptorPreviewData.germanModel
        DescriptorSheetContent(
            row = requireNotNull(model.leafById(DescriptorPreviewData.ACCENTS_ID)),
            columns = model.columns,
            isGradeMode = model.isGradeMode,
        )
    },
    RubricA11yScreen.desktop("descriptor-table-view") { DescriptorTableScreen(isEditing = false) },
    RubricA11yScreen.desktop("descriptor-table-edit") { DescriptorTableScreen(isEditing = true) },
)

@Composable
private fun EditorScreen(uiState: EditRubricUIState, layout: CriteriaTreeLayout, isDescriptorMode: Boolean = false) {
    EditRubricContent(
        uiState = uiState,
        layout = layout,
        isDescriptorMode = isDescriptorMode,
        isEditingDescriptors = false,
        openCriterionId = null,
        isScalePickerOpen = false,
        canUseForEvaluation = true,
        callbacks = EditRubricCallbacks(),
        snackbarHostState = remember { SnackbarHostState() },
        treeState = remember { CriteriaTreeState() },
    )
}

@Composable
private fun DeleteScreen(layout: CriteriaTreeLayout) {
    DeleteCriterionContent(
        title = deleteCriterionTitle(EditRubricPreviewData.grammarTarget),
        body = deleteCriterionBody(EditRubricPreviewData.grammarTarget, EditRubricPreviewData.grammarImpact),
        layout = layout,
        onCancel = {},
        onConfirm = {},
    )
}

@Composable
private fun DeleteRubricScreen(evaluationCount: Int, layout: CriteriaTreeLayout) {
    DeleteRubricContent(
        rubricName = WizardPreviewData.NAME,
        evaluationCount = evaluationCount,
        layout = layout,
        isConfirmEnabled = true,
        onConfirm = {},
        onDismiss = {},
    )
}

@Composable
private fun WeightsDialogBody(uiState: WeightsEditorUIState) {
    WeightsEditorBody(uiState = uiState, layout = CriteriaTreeLayout.Desktop, modifier = Modifier.padding(24.dp))
}

@Composable
private fun DescriptorTableScreen(isEditing: Boolean) {
    DescriptorTable(
        model = DescriptorPreviewData.germanModel,
        mode = DescriptorTableMode.EditorToggle,
        isEditing = isEditing,
        focusedCriterionId = DescriptorPreviewData.ACCENTS_ID,
        modifier = Modifier.padding(24.dp),
    )
}
