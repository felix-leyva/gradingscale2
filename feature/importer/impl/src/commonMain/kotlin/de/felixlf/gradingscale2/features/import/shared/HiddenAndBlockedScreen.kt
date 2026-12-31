package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_title
import de.felixlf.gradingscale2.core.ui.resources.shared_back
import de.felixlf.gradingscale2.entities.features.shared.ModerationLists
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleWithContext
import de.felixlf.gradingscale2.uicomponents.screenreader.ScreenReaderStep
import de.felixlf.gradingscale2.uicomponents.screenreader.screenReaderTitle
import org.jetbrains.compose.resources.stringResource

/** "Hidden and blocked" on a phone (#298, screen 07): it covers the list of Import, as a preview does. */
@Composable
internal fun HiddenAndBlockedScreen(
    lists: ModerationLists,
    onCommand: (SharedImportCommand) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenReaderStep { watched ->
        Column(modifier = modifier.then(watched).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.shared_back))
                }
                TitleWithContext(
                    title = stringResource(Res.string.moderation_list_title),
                    context = null,
                    layout = AdaptiveLayout.Phone,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    titleModifier = Modifier.screenReaderTitle(),
                )
            }
            HorizontalDivider()
            HiddenAndBlockedList(lists, onCommand, Modifier.fillMaxSize().padding(horizontal = 16.dp))
        }
    }
}

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun HiddenAndBlockedScreenPreview() = AppTheme(darkTheme = false) {
    Surface { HiddenAndBlockedScreen(SharedPreviewData.moderation, onCommand = {}, onBack = {}) }
}
