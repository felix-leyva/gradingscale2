package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_done
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_title
import de.felixlf.gradingscale2.entities.features.shared.ModerationLists
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.screenreader.screenReaderTitle
import org.jetbrains.compose.resources.stringResource

private val DIALOG_WIDTH = 560.dp

/** "Hidden and blocked" on a wide window (#298, screen 17). */
@Composable
internal fun HiddenAndBlockedDialog(lists: ModerationLists, onCommand: (SharedImportCommand) -> Unit, onDone: () -> Unit) =
    AdaptiveModal(layout = AdaptiveLayout.Desktop, onDismissRequest = onDone, maxWidth = DIALOG_WIDTH) {
        HiddenAndBlockedDialogContent(lists, onCommand, onDone)
    }

/** Only the list scrolls: "Done" stays in reach under a long one. */
@Composable
internal fun HiddenAndBlockedDialogContent(lists: ModerationLists, onCommand: (SharedImportCommand) -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.moderation_list_title),
            modifier = Modifier.screenReaderTitle(),
            style = MaterialTheme.typography.headlineSmall,
        )
        HiddenAndBlockedList(lists, onCommand, Modifier.weight(1f, fill = false))
        Button(onClick = onDone, modifier = Modifier.align(Alignment.End)) { Text(stringResource(Res.string.moderation_list_done)) }
    }
}

@Preview(widthDp = 560)
@Composable
private fun HiddenAndBlockedDialogPreview() = AppTheme(darkTheme = false) {
    Surface { HiddenAndBlockedDialogContent(SharedPreviewData.moderation, onCommand = {}, onDone = {}) }
}
