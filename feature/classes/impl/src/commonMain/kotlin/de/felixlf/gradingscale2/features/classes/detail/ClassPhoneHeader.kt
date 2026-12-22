package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_class_back_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_more_actions_cd
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.NameSaveStatusLabel
import de.felixlf.gradingscale2.features.classes.components.SerifTitle
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.isLargeFontScale
import org.jetbrains.compose.resources.stringResource

/**
 * ← · class name (serif 22/28, wraps; "Name missing" in error colour) over its meta · "✓ Saved" · ⋮ (board 52). Title,
 * meta, status and ⋮ only once the class is loaded, so a blank title never flashes "Name missing".
 */
@Composable
internal fun ClassPhoneHeader(uiState: ClassUIState, onBack: () -> Unit, onMoreActions: () -> Unit, modifier: Modifier = Modifier) {
    val showsClass = !uiState.isLoading && !uiState.isMissing
    // At 200 % the status beside the title leaves the meta a few letters per line (words break mid-word), so it moves
    // under the meta; up to 150 % it stays top right as on the board.
    val statusInColumn = isLargeFontScale()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.classes_class_back_cd))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                if (showsClass) {
                    SerifTitle(text = nameOrMissing(uiState.name), isMissing = uiState.isNameMissing)
                    Text(
                        text = classMetaText(uiState, isDesktop = false),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (statusInColumn) NameSaveStatusLabel(status = uiState.saveStatus)
                }
            }
            if (showsClass) {
                if (!statusInColumn) NameSaveStatusLabel(status = uiState.saveStatus, modifier = Modifier.padding(end = 4.dp))
                IconButton(onClick = onMoreActions, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = stringResource(Res.string.classes_more_actions_cd, nameOrMissing(uiState.name)),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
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
