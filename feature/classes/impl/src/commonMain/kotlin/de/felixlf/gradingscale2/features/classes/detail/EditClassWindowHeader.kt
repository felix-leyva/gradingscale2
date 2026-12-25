package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_close_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_edit_class
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.NameSaveStatusLabel
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/**
 * "Edit class", the save state and ×, in the sizes of the Add students header. Neutral on purpose: a window has no
 * editing colour (#68). Without [showsStatus] it is one line, where the keyboard leaves little room.
 */
@Composable
internal fun EditClassWindowHeader(
    uiState: ClassUIState,
    layout: AdaptiveLayout,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    showsStatus: Boolean = true,
) {
    val isDesktop = layout == AdaptiveLayout.Desktop
    Row(
        modifier = modifier.fillMaxWidth().padding(
            start = 24.dp,
            end = if (isDesktop) 16.dp else 12.dp,
            top = if (isDesktop) 20.dp else 0.dp,
            bottom = 8.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.rubric_evaluation_edit_class),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = if (isDesktop) 24.sp else 22.sp,
                    lineHeight = if (isDesktop) 32.sp else 28.sp,
                    fontWeight = FontWeight.Normal,
                ),
                modifier = Modifier.semantics { heading() },
            )
            if (showsStatus && !uiState.isLoading && !uiState.isMissing) NameSaveStatusLabel(status = uiState.saveStatus)
        }
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.classes_close_cd))
        }
    }
}

@Composable
private fun EditClassWindowHeaderPreview(darkTheme: Boolean, layout: AdaptiveLayout) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            NameSaveStatus.entries.forEach {
                EditClassWindowHeader(uiState = ClassesPreviewData.classNineB.copy(saveStatus = it), layout = layout, onClose = {})
            }
        }
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditClassWindowHeaderHugeFontPreview() =
    EditClassWindowHeaderPreview(darkTheme = false, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 560)
@Composable
private fun EditClassWindowHeaderDesktopDarkPreview() =
    EditClassWindowHeaderPreview(darkTheme = true, layout = AdaptiveLayout.Desktop)
