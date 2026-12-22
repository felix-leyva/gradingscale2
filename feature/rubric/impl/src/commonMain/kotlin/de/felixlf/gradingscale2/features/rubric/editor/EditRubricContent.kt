package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.editor.SaveStatus
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews

/**
 * Stateless editor: routes to the phone or desktop layout and receives every view-state value and callback, so the
 * previews need no Koin. The desktop mode comes from the window width (#18 deviation 9): rubric routes hide the nav
 * suite, so the window is the screen.
 */
@Composable
internal fun EditRubricContent(
    uiState: EditRubricUIState,
    layout: CriteriaTreeLayout,
    isDescriptorMode: Boolean,
    isEditingDescriptors: Boolean,
    openCriterionId: String?,
    isScalePickerOpen: Boolean,
    canUseForEvaluation: Boolean,
    callbacks: EditRubricCallbacks,
    snackbarHostState: SnackbarHostState,
    treeState: CriteriaTreeState,
    modifier: Modifier = Modifier,
) {
    when (layout) {
        CriteriaTreeLayout.Phone -> PhoneEditRubricLayout(
            uiState = uiState,
            isDescriptorMode = isDescriptorMode,
            openCriterionId = openCriterionId,
            canUseForEvaluation = canUseForEvaluation,
            callbacks = callbacks,
            snackbarHostState = snackbarHostState,
            treeState = treeState,
            modifier = modifier,
        )
        CriteriaTreeLayout.Desktop -> {
            val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
            DesktopEditRubricLayout(
                uiState = uiState,
                mode = EditRubricDesktopLayoutMode.forWindowWidth(windowWidth),
                isEditingDescriptors = isEditingDescriptors,
                isScalePickerOpen = isScalePickerOpen,
                canUseForEvaluation = canUseForEvaluation,
                callbacks = callbacks,
                snackbarHostState = snackbarHostState,
                treeState = treeState,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun EditorContentPreview(
    darkTheme: Boolean,
    uiState: EditRubricUIState,
    isDescriptorMode: Boolean = false,
    layout: CriteriaTreeLayout? = null,
) = AppTheme(darkTheme = darkTheme) {
    EditRubricContent(
        uiState = uiState,
        layout = layout ?: currentCriteriaTreeLayout(),
        isDescriptorMode = isDescriptorMode,
        isEditingDescriptors = false,
        openCriterionId = null,
        isScalePickerOpen = false,
        canUseForEvaluation = uiState.canUseForEvaluation,
        callbacks = EditRubricCallbacks(),
        snackbarHostState = remember { SnackbarHostState() },
        treeState = remember { CriteriaTreeState() },
    )
}

@FormFactorPreviews
@Composable
private fun EditRubricContentDefaultPreview() = EditorContentPreview(darkTheme = false, uiState = EditRubricPreviewData.state())

@FormFactorPreviews
@Composable
private fun EditRubricContentInUseDarkPreview() =
    EditorContentPreview(darkTheme = true, uiState = EditRubricPreviewData.state(isInUse = true))

@FormFactorPreviews
@Composable
private fun EditRubricContentNameMissingPreview() =
    EditorContentPreview(darkTheme = false, uiState = EditRubricPreviewData.state(name = "", isInUse = true))

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EditRubricContentDescriptorModePreview() =
    EditorContentPreview(
        darkTheme = false,
        uiState = EditRubricPreviewData.state(),
        isDescriptorMode = true,
        layout = CriteriaTreeLayout.Phone,
    )

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EditRubricContentDescriptorModeDarkPreview() =
    EditorContentPreview(
        darkTheme = true,
        uiState = EditRubricPreviewData.state(),
        isDescriptorMode = true,
        layout = CriteriaTreeLayout.Phone,
    )

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EditRubricContentCustomLevelsInUsePreview() =
    EditorContentPreview(darkTheme = false, uiState = EditRubricPreviewData.customLevelsInUse(), layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EditRubricContentScaleDeletedPreview() =
    EditorContentPreview(
        darkTheme = false,
        uiState = EditRubricPreviewData.scaleDeleted(isInUse = false),
        layout = CriteriaTreeLayout.Phone,
    )

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EditRubricContentScaleDeletedLockedDarkPreview() =
    EditorContentPreview(darkTheme = true, uiState = EditRubricPreviewData.scaleDeleted(isInUse = true), layout = CriteriaTreeLayout.Phone)

@FormFactorPreviews
@Composable
private fun EditRubricContentWithoutLevelsPreview() =
    EditorContentPreview(darkTheme = false, uiState = EditRubricPreviewData.withoutLevels())

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EditRubricContentPendingPreview() = EditorContentPreview(
    darkTheme = false,
    uiState = EditRubricPreviewData.state(saveStatus = SaveStatus.Pending),
    layout = CriteriaTreeLayout.Phone,
)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun EditRubricContentFailedDarkPreview() = EditorContentPreview(
    darkTheme = true,
    uiState = EditRubricPreviewData.state(saveStatus = SaveStatus.Failed),
    layout = CriteriaTreeLayout.Phone,
)

@FormFactorPreviews
@Composable
private fun EditRubricContentMissingPreview() = EditorContentPreview(darkTheme = false, uiState = EditRubricPreviewData.missing)
