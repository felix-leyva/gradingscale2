package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.first_sync_background
import de.felixlf.gradingscale2.core.ui.resources.first_sync_combining
import de.felixlf.gradingscale2.core.ui.resources.first_sync_downloading
import de.felixlf.gradingscale2.core.ui.resources.first_sync_keep_working
import de.felixlf.gradingscale2.core.ui.resources.first_sync_progress_items
import de.felixlf.gradingscale2.core.ui.resources.first_sync_progress_title
import de.felixlf.gradingscale2.core.ui.resources.first_sync_uploading
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncCommand
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncStep
import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncPart
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** How far the first sync is (v1 04). */
@Composable
internal fun FirstSyncProgressStep(step: FirstSyncStep.Progress, onCommand: (FirstSyncCommand) -> Unit = {}) =
    StepColumn(title = stringResource(Res.string.first_sync_progress_title)) {
        ProgressBar(step.parts)
        Text(
            text = summary(step.direction, step.parts),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val current = step.parts.indexOfFirst { !it.isDone }
        step.parts.forEachIndexed { index, part ->
            SyncPartRow(
                group = part.group,
                status = when {
                    part.isDone -> SyncPartStatus.Done
                    index == current -> SyncPartStatus.Syncing
                    else -> SyncPartStatus.Waiting
                },
            )
        }
        Text(
            text = stringResource(Res.string.first_sync_keep_working),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SecondaryButton(text = stringResource(Res.string.first_sync_background), enabled = true, onClick = {
            onCommand(FirstSyncCommand.ContinueInBackground)
        })
    }

private val FirstSyncPart.isDone: Boolean
    get() = total?.let { done >= it } == true

/** Without an end while a total is not known. */
@Composable
private fun ProgressBar(parts: ImmutableList<FirstSyncPart>) {
    val total = parts.knownTotal()
    if (total == null || total == 0) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(progress = { parts.sumOf { it.done }.toFloat() / total }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun summary(direction: SetupDirection, parts: ImmutableList<FirstSyncPart>): String {
    val what = stringResource(
        when (direction) {
            SetupDirection.Download -> Res.string.first_sync_downloading
            SetupDirection.Upload -> Res.string.first_sync_uploading
            SetupDirection.Combine -> Res.string.first_sync_combining
        },
    )
    // Without the count the phrase opens the line.
    val total = parts.knownTotal() ?: return what.replaceFirstChar { it.uppercase() }
    return stringResource(Res.string.first_sync_progress_items, parts.sumOf { it.done }, total, what)
}

private fun ImmutableList<FirstSyncPart>.knownTotal(): Int? = mapNotNull { it.total }.takeIf { it.size == size }?.sum()

@Preview(widthDp = 390)
@Composable
private fun FirstSyncProgressStepPreview() = AppTheme(darkTheme = false) {
    Surface { FirstSyncProgressStep(previewProgress) }
}

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun FirstSyncProgressStepLargeFontDarkPreview() = AppTheme(darkTheme = true) {
    Surface { FirstSyncProgressStep(previewProgressWithoutTotals) }
}
