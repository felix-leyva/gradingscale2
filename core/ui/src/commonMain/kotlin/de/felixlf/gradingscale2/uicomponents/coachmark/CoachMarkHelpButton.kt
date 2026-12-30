package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_menu_help
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Shows the marks of [screen] again. Without an app around the screen it is drawn, so that previews show it, and does nothing. */
@Composable
fun CoachMarkHelpButton(screen: CoachMarkScreen, modifier: Modifier = Modifier) {
    val coachMarks = LocalCoachMarks.current
    IconButton(onClick = { coachMarks?.replay(screen) }, modifier = modifier) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
            contentDescription = stringResource(Res.string.gradescale_list_menu_help),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Preview
@Composable
private fun CoachMarkHelpButtonPreview() = AppTheme(darkTheme = false) {
    CoachMarkHelpButton(CoachMarkScreen.GradeScaleList)
}
