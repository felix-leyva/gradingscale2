package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_empty
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_intro
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_ok_all
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_title
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesCommand
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIState
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The list, for a sheet and for a panel; it scrolls as a whole, so large text never leaves the button out of reach. */
@Composable
internal fun SyncChangesContent(
    uiState: SyncChangesUIState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    onCommand: (SyncChangesCommand) -> Unit = {},
    onSeeGrades: (SyncNotice.GradesSetAside) -> Unit = {},
    onOpenClass: (classId: String) -> Unit = {},
    onOpenRubric: (rubricId: String) -> Unit = {},
    onSendReport: (SyncNotice.NotAccepted) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val idsToConfirm = rememberIdsToConfirm(uiState, listState)
    LazyColumn(modifier = modifier.fillMaxWidth(), state = listState, contentPadding = contentPadding) {
        item(key = "header", contentType = "header") { SyncChangesHeader(uiState) }
        items(uiState.changes, key = { it.listKey() }, contentType = { "change" }) { change ->
            SyncChangeRow(
                change = change,
                isAllElseSynced = uiState.isAllElseSynced,
                isAddressShown = uiState.reportNotOpened != null && uiState.reportNotOpened == change.notice.subject &&
                    change.notice is SyncNotice.NotAccepted,
                onCommand = onCommand,
                onSeeGrades = onSeeGrades,
                onOpenClass = onOpenClass,
                onOpenRubric = onOpenRubric,
                onSendReport = onSendReport,
            )
        }
        if (idsToConfirm.isNotEmpty()) {
            item(key = "ok-all", contentType = "ok-all") {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    onClick = { onCommand(SyncChangesCommand.Confirm(idsToConfirm)) },
                ) { Text(stringResource(Res.string.sync_changes_ok_all)) }
            }
        }
    }
}

@Composable
private fun SyncChangesHeader(uiState: SyncChangesUIState) {
    Text(
        text = stringResource(Res.string.sync_changes_title),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
    )
    if (!uiState.isLoaded) return
    Text(
        text = stringResource(if (uiState.isEmpty) Res.string.sync_changes_empty else Res.string.sync_changes_intro),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 12.dp),
    )
}

/** By ids, never by names: the list saves the keys of its items. */
internal fun SyncChange.listKey(): String = when (val notice = notice) {
    is SyncNotice.DeletedElsewhere -> "notice ${notice.id}"
    is SyncNotice.GradesSetAside -> "notice ${notice.id}"
    is SyncNotice.ClassIsBack -> "notice ${notice.id}"
    is SyncNotice.RubricIsBack -> "notice ${notice.id}"
    is SyncNotice.RubricCombined -> "notice ${notice.id}"
    is SyncNotice.LevelsGone -> "notice ${notice.id}"
    is SyncNotice.ScaleGone -> "notice ${notice.id}"
    is SyncNotice.NotAccepted -> "refused ${notice.subject.collection} ${notice.subject.components.joinToString(" ")}"
}

@Preview(widthDp = 390)
@Composable
private fun SyncChangesContentPreview() = AppTheme(darkTheme = false) {
    Surface { SyncChangesContent(previewSyncChanges()) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SyncChangesContentEmptyPreview() = AppTheme(darkTheme = true) {
    Surface { SyncChangesContent(SyncChangesUIState(isLoaded = true)) }
}
