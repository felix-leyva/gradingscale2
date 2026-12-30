package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.moderation_action
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/** Opens the app's [menu] at itself: a flag on a phone, where the header is narrow; with its words on a wide window. */
@Composable
internal fun ReportOrBlockButton(shown: SharedPreviewState.Shown, layout: AdaptiveLayout, menu: SharedModerationMenu) {
    val label = stringResource(Res.string.moderation_action)
    var isOpen by remember(shown.id) { mutableStateOf(false) }
    Box {
        if (layout == AdaptiveLayout.Desktop) {
            TextButton(onClick = { isOpen = true }) {
                Icon(Icons.Outlined.Flag, contentDescription = null)
                Text(label, Modifier.padding(start = 8.dp))
            }
        } else {
            IconButton(onClick = { isOpen = true }) {
                Icon(Icons.Outlined.Flag, contentDescription = label)
            }
        }
        menu(shown, isOpen) { isOpen = false }
    }
}

@Preview
@Composable
private fun ReportOrBlockButtonPreview() = AppTheme(darkTheme = false) {
    Surface { ReportOrBlockButton(SharedPreviewData.shownRubric, AdaptiveLayout.Desktop) { _, _, _ -> } }
}
