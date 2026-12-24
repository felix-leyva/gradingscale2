package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_more_actions_cd
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleIconButton
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/** ← · the coloured class title · ⋮, the menu only once the class is loaded. */
@Composable
internal fun ClassPhoneHeader(uiState: ClassUIState, onBack: () -> Unit, onMoreActions: () -> Unit, modifier: Modifier = Modifier) {
    EditingClassTopBar(uiState = uiState, layout = AdaptiveLayout.Phone, onBack = onBack, modifier = modifier) {
        if (!uiState.isLoading && !uiState.isMissing) {
            TitleIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = stringResource(Res.string.classes_more_actions_cd, nameOrMissing(uiState.name)),
                onClick = onMoreActions,
            )
        }
    }
}

@Composable
private fun ClassPhoneHeaderPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ClassPhoneHeader(uiState = uiState, onBack = {}, onMoreActions = {})
    }
}

@Preview(widthDp = 360)
@Composable
private fun ClassPhoneHeaderLightPreview() = ClassPhoneHeaderPreview(darkTheme = false, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 360)
@Composable
private fun ClassPhoneHeaderBlankDarkPreview() = ClassPhoneHeaderPreview(darkTheme = true, uiState = ClassesPreviewData.blankName)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ClassPhoneHeaderHugeFontPreview() = ClassPhoneHeaderPreview(darkTheme = false, uiState = ClassesPreviewData.archived)
