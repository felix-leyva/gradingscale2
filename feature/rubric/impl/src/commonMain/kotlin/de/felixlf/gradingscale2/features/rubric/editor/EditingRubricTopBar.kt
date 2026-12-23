package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_back_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_not_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_saving
import de.felixlf.gradingscale2.core.ui.resources.title_editing_rubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.editor.SaveStatus
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.EditingTopBar
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleIconButton
import org.jetbrains.compose.resources.stringResource

/**
 * ← · rubric name over "Editing rubric · Saved", for both editor layouts. Name and save status only once the rubric is
 * loaded, so a blank title never flashes "Name missing".
 */
@Composable
internal fun EditingRubricTopBar(
    uiState: EditRubricUIState,
    layout: CriteriaTreeLayout,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val showsRubric = !uiState.isLoading && !uiState.isMissing
    EditingTopBar(
        title = uiState.name.takeIf { showsRubric },
        context = stringResource(Res.string.title_editing_rubric),
        layout = layout,
        modifier = modifier,
        status = if (showsRubric) saveStatusText(uiState.saveStatus) else null,
        isStatusUrgent = uiState.saveStatus == SaveStatus.Failed,
        navigationIcon = {
            TitleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(Res.string.rubric_editor_back_cd), onBack)
        },
        actions = actions,
    )
}

@Composable
private fun saveStatusText(status: SaveStatus): String = stringResource(
    when (status) {
        SaveStatus.Saved -> Res.string.rubric_editor_saved
        SaveStatus.Pending -> Res.string.rubric_editor_saving
        SaveStatus.Failed -> Res.string.rubric_editor_not_saved
    },
)

@Composable
private fun EditingRubricTopBarPreview(darkTheme: Boolean, uiState: EditRubricUIState) = AppTheme(darkTheme = darkTheme) {
    EditingRubricTopBar(uiState = uiState, layout = CriteriaTreeLayout.Phone, onBack = {})
}

@Preview(widthDp = 390)
@Composable
private fun EditingRubricTopBarLightPreview() = EditingRubricTopBarPreview(darkTheme = false, uiState = EditRubricPreviewData.state())

@Preview(widthDp = 390)
@Composable
private fun EditingRubricTopBarNotSavedDarkPreview() =
    EditingRubricTopBarPreview(darkTheme = true, uiState = EditRubricPreviewData.state(name = "", saveStatus = SaveStatus.Failed))

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditingRubricTopBarHugeFontPreview() =
    EditingRubricTopBarPreview(darkTheme = false, uiState = EditRubricPreviewData.state(saveStatus = SaveStatus.Pending))
