package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_sync_word_only_here
import de.felixlf.gradingscale2.core.ui.resources.account_sync_word_synced
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_back_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_not_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_saving
import de.felixlf.gradingscale2.core.ui.resources.title_editing_rubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.editor.SaveStatus
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.EditingTopBar
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleIconButton
import org.jetbrains.compose.resources.stringResource

/**
 * ← · rubric name over "Editing rubric · Saved", for both editor layouts. Name and save status only once the rubric is
 * loaded, so a blank title never flashes "Name missing". "Saved" gives way to "Synced" or "Saved on this device", while
 * screen readers keep hearing "Saved": uploads change the word by themselves, during typing.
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
    val saveText = saveStatusText(uiState.saveStatus)
    EditingTopBar(
        title = uiState.name.takeIf { showsRubric },
        context = stringResource(Res.string.title_editing_rubric),
        layout = layout,
        modifier = modifier,
        status = if (showsRubric) syncWordText(uiState.shownSyncWord) ?: saveText else null,
        statusIcon = syncWordIcon(uiState.shownSyncWord),
        spokenStatus = saveText,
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
private fun syncWordText(word: SyncWord): String? = when (word) {
    SyncWord.Unsaid -> null
    SyncWord.Synced -> stringResource(Res.string.account_sync_word_synced)
    is SyncWord.OnlyHere -> stringResource(Res.string.account_sync_word_only_here)
}

private fun syncWordIcon(word: SyncWord): ImageVector? = when (word) {
    SyncWord.Unsaid -> null
    SyncWord.Synced -> Icons.Rounded.CloudDone
    is SyncWord.OnlyHere -> Icons.Rounded.CloudOff
}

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

@Preview(widthDp = 390)
@Composable
private fun EditingRubricTopBarSyncedLightPreview() =
    EditingRubricTopBarPreview(darkTheme = false, uiState = EditRubricPreviewData.state(syncWord = SyncWord.Synced))

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditingRubricTopBarOnlyHereDarkPreview() =
    EditingRubricTopBarPreview(darkTheme = true, uiState = EditRubricPreviewData.state(syncWord = SyncWord.OnlyHere(waitingChanges = 3)))
