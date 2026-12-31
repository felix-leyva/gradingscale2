package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_no_mail
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_ok
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_open_class
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_see_grades
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_send_report
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_try_again
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_open_rubric
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesCommand
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.AppContact
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** One line: a divider, the icon, what happened and what can be done about it. A line with nothing left to confirm is quieter. */
@Composable
internal fun SyncChangeRow(
    change: SyncChange,
    isAllElseSynced: Boolean,
    modifier: Modifier = Modifier,
    isAddressShown: Boolean = false,
    onCommand: (SyncChangesCommand) -> Unit = {},
    onSeeGrades: (SyncNotice.GradesSetAside) -> Unit = {},
    onOpenClass: (classId: String) -> Unit = {},
    onOpenRubric: (rubricId: String) -> Unit = {},
    onSendReport: (SyncNotice.NotAccepted) -> Unit = {},
) {
    Column(modifier) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.padding(top = 12.dp, bottom = 4.dp)) {
            Icon(
                imageVector = change.notice.icon(),
                contentDescription = change.notice.iconName(),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column {
                SyncChangeWords(change, isAllElseSynced)
                if (isAddressShown) NoMailText()
                FlowRow(Modifier.offset(x = -BUTTON_TEXT_INSET)) {
                    SyncChangeActions(change, onCommand, onSeeGrades, onOpenClass, onOpenRubric, onSendReport)
                }
            }
        }
    }
}

/** What a [TextButton] keeps free before its text, so that the actions line up with the words above them. */
private val BUTTON_TEXT_INSET = 12.dp

/** Read as one by a screen reader, before the actions. */
@Composable
private fun SyncChangeWords(change: SyncChange, isAllElseSynced: Boolean) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = change.title(),
            style = MaterialTheme.typography.titleMedium,
            color = if (change.isToLookAt) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = change.text(isAllElseSynced),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NoMailText() {
    SelectionContainer {
        Text(
            text = stringResource(Res.string.sync_changes_no_mail, AppContact.EMAIL),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun SyncChangeActions(
    change: SyncChange,
    onCommand: (SyncChangesCommand) -> Unit,
    onSeeGrades: (SyncNotice.GradesSetAside) -> Unit,
    onOpenClass: (classId: String) -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onSendReport: (SyncNotice.NotAccepted) -> Unit,
) {
    // Also for a line which was confirmed: this is the only way to the grades.
    change.setAside?.let { setAside ->
        Action(pluralStringResource(Res.plurals.sync_changes_see_grades, setAside.grades.size, setAside.grades.size)) {
            onSeeGrades(setAside)
        }
    }
    when (val notice = change.notice) {
        is SyncNotice.ClassIsBack -> Action(stringResource(Res.string.sync_changes_open_class)) {
            onOpenClass(notice.subject.components.first())
        }
        is SyncNotice.RubricIsBack -> Action(stringResource(Res.string.sync_set_aside_open_rubric)) {
            onOpenRubric(notice.subject.components.first())
        }
        is SyncNotice.NotAccepted -> {
            Action(stringResource(Res.string.sync_changes_try_again)) { onCommand(SyncChangesCommand.TryAgain(notice.subject)) }
            Action(stringResource(Res.string.sync_changes_send_report)) { onSendReport(notice) }
        }
        is SyncNotice.DeletedElsewhere, is SyncNotice.GradesSetAside, is SyncNotice.RubricCombined,
        is SyncNotice.LevelsGone, is SyncNotice.ScaleGone,
        -> Unit
    }
    if (change.idsToConfirm.isNotEmpty()) {
        Action(stringResource(Res.string.sync_changes_ok)) { onCommand(SyncChangesCommand.Confirm(change.idsToConfirm)) }
    }
}

@Composable
private fun Action(text: String, onClick: () -> Unit) {
    // Narrower than Material's own minimum, so that a short word such as "OK" lines up too.
    TextButton(onClick = onClick, modifier = Modifier.widthIn(min = 48.dp)) { Text(text) }
}

@Preview(widthDp = 390)
@Composable
private fun SyncChangeRowPreview() = AppTheme(darkTheme = false) {
    Surface { SyncChangeRow(previewSyncChanges().changes.first(), isAllElseSynced = true) }
}

@Preview(widthDp = 390)
@Composable
private fun SyncChangeRowLevelsGonePreview() = AppTheme(darkTheme = true) {
    Surface { SyncChangeRow(SyncChange(previewLevelsGone(id = 1), levelsGone = previewLevelsGone(id = 1)), isAllElseSynced = true) }
}

@Preview(widthDp = 390)
@Composable
private fun SyncChangeRowScaleGonePreview() = AppTheme(darkTheme = false) {
    Surface {
        Column {
            listOf(false, true).forEach { isLocked ->
                SyncChangeRow(SyncChange(previewScaleGone(id = 1, isScaleLocked = isLocked)), isAllElseSynced = true)
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SyncChangeRowRubricBackPreview() = AppTheme(darkTheme = true) {
    Surface {
        Column {
            DeletedWhere.entries.forEach { deleted ->
                SyncChangeRow(SyncChange(previewRubricBack(id = 1, deleted = deleted)), isAllElseSynced = true)
            }
        }
    }
}
