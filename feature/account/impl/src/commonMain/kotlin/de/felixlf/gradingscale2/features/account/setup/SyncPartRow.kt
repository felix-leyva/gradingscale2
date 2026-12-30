package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.first_sync_group_classes
import de.felixlf.gradingscale2.core.ui.resources.first_sync_group_evaluations
import de.felixlf.gradingscale2.core.ui.resources.first_sync_group_rubrics
import de.felixlf.gradingscale2.core.ui.resources.first_sync_group_scales
import de.felixlf.gradingscale2.core.ui.resources.first_sync_status_done
import de.felixlf.gradingscale2.core.ui.resources.first_sync_status_syncing
import de.felixlf.gradingscale2.core.ui.resources.first_sync_status_waiting
import de.felixlf.gradingscale2.entities.sync.setup.SyncGroup
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** One kind of data and how far it is, in words too; a screen reader takes it as one item. */
@Composable
internal fun SyncPartRow(group: SyncGroup, status: SyncPartStatus) {
    val icon = when (status) {
        SyncPartStatus.Done -> Icons.Outlined.Check
        SyncPartStatus.Syncing -> Icons.Outlined.Sync
        SyncPartStatus.Waiting -> Icons.Outlined.Schedule
    }
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(icon, contentDescription = null, tint = if (status == SyncPartStatus.Done) MaterialTheme.colorScheme.primary else muted)
        Text(text = stringResource(group.label()), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(text = stringResource(status.label()), style = MaterialTheme.typography.labelMedium, color = muted)
    }
}

private fun SyncGroup.label() = when (this) {
    SyncGroup.Scales -> Res.string.first_sync_group_scales
    SyncGroup.Rubrics -> Res.string.first_sync_group_rubrics
    SyncGroup.ClassesAndPupils -> Res.string.first_sync_group_classes
    SyncGroup.EvaluationsAndGrades -> Res.string.first_sync_group_evaluations
}

private fun SyncPartStatus.label() = when (this) {
    SyncPartStatus.Done -> Res.string.first_sync_status_done
    SyncPartStatus.Syncing -> Res.string.first_sync_status_syncing
    SyncPartStatus.Waiting -> Res.string.first_sync_status_waiting
}

@Preview(widthDp = 390)
@Composable
private fun SyncPartRowPreview() = AppTheme(darkTheme = false) {
    Surface { SyncPartRow(SyncGroup.ClassesAndPupils, SyncPartStatus.Syncing) }
}
