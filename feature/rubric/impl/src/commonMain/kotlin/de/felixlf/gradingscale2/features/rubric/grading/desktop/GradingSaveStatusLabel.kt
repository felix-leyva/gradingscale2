package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_sync_word_only_here
import de.felixlf.gradingscale2.core.ui.resources.account_sync_word_only_here_waiting
import de.felixlf.gradingscale2.core.ui.resources.account_sync_word_synced
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_not_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_saving
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * "✓ Saved" / "Saving…" / "! Not saved" (error) for the current student (#22 OQ-11), announced politely when it changes.
 * A saved state says more with sync: "Synced", or an amber "Saved on this device · 3 changes waiting". Screen readers
 * keep hearing "Saved": uploads change these words by themselves, during grading.
 */
@Composable
internal fun GradingSaveStatusLabel(
    saveStatus: GradingSaveStatus,
    modifier: Modifier = Modifier,
    syncWord: SyncWord = SyncWord.Unsaid,
) {
    // "Saving…" and "Not saved" always win over a sync word.
    val word = if (saveStatus == GradingSaveStatus.Saved) syncWord else SyncWord.Unsaid
    val spoken = stringResource(textFor(saveStatus))
    val semantics = modifier.clearAndSetSemantics {
        liveRegion = LiveRegionMode.Polite
        text = AnnotatedString(spoken)
    }
    val color = if (saveStatus == GradingSaveStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    // One node around every look: a live region that is created anew is announced again.
    Box(modifier = semantics) {
        when (word) {
            SyncWord.Unsaid -> StatusLine(iconFor(saveStatus), spoken, color)
            SyncWord.Synced -> StatusLine(Icons.Rounded.CloudDone, stringResource(Res.string.account_sync_word_synced), color)
            is SyncWord.OnlyHere -> OnlyHerePill(word.waitingChanges)
        }
    }
}

@Composable
private fun OnlyHerePill(waitingChanges: Int) = Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.rubricColors.warningContainer,
    contentColor = MaterialTheme.rubricColors.onWarningContainer,
) {
    StatusLine(
        icon = Icons.Rounded.CloudOff,
        text = onlyHereText(waitingChanges),
        color = MaterialTheme.rubricColors.onWarningContainer,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun StatusLine(icon: ImageVector, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text = text, style = desktopTextStyle(12, 16), color = color, modifier = Modifier.widthIn(max = WORD_MAX_WIDTH))
    }
}

@Composable
private fun onlyHereText(waitingChanges: Int): String = if (waitingChanges > 0) {
    pluralStringResource(Res.plurals.account_sync_word_only_here_waiting, waitingChanges, waitingChanges)
} else {
    stringResource(Res.string.account_sync_word_only_here)
}

/** A long pill wraps instead of squeezing the title beside it. */
private val WORD_MAX_WIDTH = 320.dp

private fun iconFor(saveStatus: GradingSaveStatus): ImageVector = when (saveStatus) {
    GradingSaveStatus.Saved -> Icons.Rounded.Check
    GradingSaveStatus.Saving -> Icons.Rounded.Sync
    GradingSaveStatus.Failed -> Icons.Rounded.ErrorOutline
}

private fun textFor(saveStatus: GradingSaveStatus): StringResource = when (saveStatus) {
    GradingSaveStatus.Saved -> Res.string.rubric_grading_desktop_saved
    GradingSaveStatus.Saving -> Res.string.rubric_grading_desktop_saving
    GradingSaveStatus.Failed -> Res.string.rubric_grading_desktop_not_saved
}

@Composable
private fun GradingSaveStatusLabelsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GradingSaveStatus.entries.forEach { GradingSaveStatusLabel(saveStatus = it) }
            listOf(SyncWord.Synced, SyncWord.OnlyHere(waitingChanges = 0), SyncWord.OnlyHere(waitingChanges = 3)).forEach {
                GradingSaveStatusLabel(saveStatus = GradingSaveStatus.Saved, syncWord = it)
            }
        }
    }
}

@Preview
@Composable
private fun GradingSaveStatusLabelLightPreview() = GradingSaveStatusLabelsPreview(darkTheme = false)

@Preview
@Composable
private fun GradingSaveStatusLabelDarkPreview() = GradingSaveStatusLabelsPreview(darkTheme = true)
