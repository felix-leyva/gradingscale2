package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.back_to_evaluation_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_archived_lower
import de.felixlf.gradingscale2.core.ui.resources.classes_back_cd
import de.felixlf.gradingscale2.core.ui.resources.title_editing_class
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.metaPairText
import de.felixlf.gradingscale2.features.classes.components.nameSaveStatusText
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.BackTarget
import de.felixlf.gradingscale2.uicomponents.adaptive.EditingTopBar
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalBackTarget
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleIconButton
import org.jetbrains.compose.resources.stringResource

/**
 * Class name over "Editing class · Saved" ("Editing class · archived · Saved"), for the class route (← with [onBack]) and
 * for the pane of the wide Classes tab ([onBack] = null). Name and status only once the class is loaded, so a blank
 * title never flashes "Name missing".
 */
@Composable
internal fun EditingClassTopBar(
    uiState: ClassUIState,
    layout: AdaptiveLayout,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val showsClass = !uiState.isLoading && !uiState.isMissing
    val editing = stringResource(Res.string.title_editing_class)
    EditingTopBar(
        title = uiState.name.takeIf { showsClass },
        context = if (uiState.isArchived) metaPairText(editing, stringResource(Res.string.classes_archived_lower)) else editing,
        layout = layout,
        modifier = modifier,
        status = if (showsClass) nameSaveStatusText(uiState.saveStatus) else null,
        isStatusUrgent = uiState.saveStatus == NameSaveStatus.Failed,
        isTopOfScreen = onBack != null,
        navigationIcon = onBack?.let { back ->
            {
                TitleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, classBackDescription(), back)
            }
        },
        actions = actions,
    )
}

@Composable
private fun classBackDescription(): String = stringResource(
    if (LocalBackTarget.current == BackTarget.Evaluation) Res.string.back_to_evaluation_cd else Res.string.classes_back_cd,
)

@Composable
private fun EditingClassTopBarPreview(darkTheme: Boolean, layout: AdaptiveLayout, onBack: (() -> Unit)?) = AppTheme(darkTheme = darkTheme) {
    Column {
        listOf(ClassesPreviewData.classNineB, ClassesPreviewData.archived, ClassesPreviewData.blankName, ClassUIState.Loading).forEach {
            EditingClassTopBar(uiState = it, layout = layout, onBack = onBack)
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun EditingClassTopBarPhonePreview() =
    EditingClassTopBarPreview(darkTheme = false, layout = AdaptiveLayout.Phone, onBack = {})

@Preview(widthDp = 1020)
@Composable
private fun EditingClassTopBarPaneDarkPreview() =
    EditingClassTopBarPreview(darkTheme = true, layout = AdaptiveLayout.Desktop, onBack = null)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditingClassTopBarHugeFontPreview() =
    EditingClassTopBarPreview(darkTheme = false, layout = AdaptiveLayout.Phone, onBack = {})
