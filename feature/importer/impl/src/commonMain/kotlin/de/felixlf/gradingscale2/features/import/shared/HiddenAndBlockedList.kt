package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.mine_kind_rubric
import de.felixlf.gradingscale2.core.ui.resources.mine_kind_scale
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_blocked_from
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_empty
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_hidden_on
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_note
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_show
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_show_cd
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_unblock
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_unblock_cd
import de.felixlf.gradingscale2.core.ui.resources.moderation_no_name
import de.felixlf.gradingscale2.core.ui.resources.moderation_not_saved
import de.felixlf.gradingscale2.core.ui.resources.shared_months
import de.felixlf.gradingscale2.entities.features.shared.ModerationLists
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** People first, then items, each newest first, with the way to take it back (#298). */
@Composable
internal fun HiddenAndBlockedList(lists: ModerationLists, onCommand: (SharedImportCommand) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (lists.hasFailed) {
            item(key = "failed") {
                Text(
                    text = stringResource(Res.string.moderation_not_saved),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        if (lists.size == 0) {
            item(key = "empty") { SharedMessage(stringResource(Res.string.moderation_list_empty)) }
        } else {
            items(lists.blocked, key = { "blocked-${it.code.value}" }) { sharer ->
                BlockedRow(sharer) { onCommand(SharedImportCommand.Unblock(sharer.code)) }
            }
            items(lists.hidden, key = { "hidden-${it.id.value}" }) { share ->
                HiddenRow(share) { onCommand(SharedImportCommand.ShowAgain(share.id)) }
            }
            item(key = "note") {
                Text(
                    text = stringResource(Res.string.moderation_list_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BlockedRow(sharer: BlockedSharer, onUnblock: () -> Unit) {
    val name = sharer.sharedBy ?: stringResource(Res.string.moderation_no_name)
    HiddenAndBlockedRow(
        icon = Icons.Outlined.Person,
        title = name,
        about = stringResource(Res.string.moderation_list_blocked_from, sharer.fromItem, dateOf(sharer.blockedAt)),
        actionText = stringResource(Res.string.moderation_list_unblock),
        actionDescription = stringResource(Res.string.moderation_list_unblock_cd, name, sharer.fromItem),
        onAction = onUnblock,
    )
}

@Composable
private fun HiddenRow(share: HiddenShare, onShow: () -> Unit) {
    val kind = stringResource(
        when (share.type) {
            SharedType.GradeScales -> Res.string.mine_kind_scale
            SharedType.Rubrics -> Res.string.mine_kind_rubric
        },
    )
    HiddenAndBlockedRow(
        icon = Icons.Outlined.Description,
        title = share.name,
        about = stringResource(Res.string.moderation_list_hidden_on, kind, dateOf(share.hiddenAt)),
        actionText = stringResource(Res.string.moderation_list_show),
        actionDescription = stringResource(Res.string.moderation_list_show_cd, share.name),
        onAction = onShow,
    )
}

/** Empty until the names of the months are read. */
@Composable
private fun dateOf(millis: Long): String =
    stringArrayResource(Res.array.shared_months).takeIf { it.isNotEmpty() }?.let { dayAndMonth(millis, it) }.orEmpty()

@Preview(widthDp = 390)
@Composable
private fun HiddenAndBlockedListPreview() = AppTheme(darkTheme = false) {
    Surface { HiddenAndBlockedList(SharedPreviewData.moderation, onCommand = {}) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun HiddenAndBlockedListEmptyPreview() = AppTheme(darkTheme = true) {
    Surface { HiddenAndBlockedList(ModerationLists(hasFailed = true), onCommand = {}) }
}
