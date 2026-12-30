package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_new_class
import de.felixlf.gradingscale2.core.ui.resources.classes_title
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.ListTopBar
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import org.jetbrains.compose.resources.stringResource

/** Desktop header (board 61): serif "Classes" 24/32, the "?" and the filled "+ New class" pill; wraps instead of clipping. */
@Composable
internal fun ClassesDesktopHeader(isLoading: Boolean, onNewClass: () -> Unit, modifier: Modifier = Modifier) {
    ListTopBar(title = stringResource(Res.string.classes_title), layout = AdaptiveLayout.Desktop, modifier = modifier) {
        if (!isLoading) CoachMarkHelpButton(CoachMarkScreen.Classes)
        Button(
            onClick = onNewClass,
            modifier = Modifier.heightIn(min = 40.dp).coachMarkAnchor(CoachMarkTarget.NewClass, isReady = !isLoading),
            contentPadding = PaddingValues(start = 14.dp, end = 20.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = stringResource(Res.string.classes_new_class), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun ClassesDesktopHeaderPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) { ClassesDesktopHeader(isLoading = false, onNewClass = {}) }
}

@Preview(widthDp = 840)
@Composable
private fun ClassesDesktopHeaderLightPreview() = ClassesDesktopHeaderPreview(darkTheme = false)

@Preview(widthDp = 840)
@Composable
private fun ClassesDesktopHeaderDarkPreview() = ClassesDesktopHeaderPreview(darkTheme = true)
