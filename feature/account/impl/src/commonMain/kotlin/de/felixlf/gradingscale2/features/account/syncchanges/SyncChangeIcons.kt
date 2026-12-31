package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_icon_class
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_icon_deleted
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_icon_problem
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_icon_rubric
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import org.jetbrains.compose.resources.stringResource

internal fun SyncNotice.icon(): ImageVector = when (this) {
    is SyncNotice.DeletedElsewhere -> Icons.Outlined.Delete
    is SyncNotice.GradesSetAside, is SyncNotice.RubricCombined, is SyncNotice.LevelsGone, is SyncNotice.ScaleGone,
    is SyncNotice.RubricIsBack,
    -> Icons.Default.Checklist
    is SyncNotice.ClassIsBack -> Icons.Outlined.Group
    is SyncNotice.NotAccepted -> Icons.Outlined.ErrorOutline
}

/** What a screen reader says for the icon. */
@Composable
internal fun SyncNotice.iconName(): String = stringResource(
    when (this) {
        is SyncNotice.DeletedElsewhere -> Res.string.sync_changes_icon_deleted
        is SyncNotice.GradesSetAside, is SyncNotice.RubricCombined, is SyncNotice.LevelsGone, is SyncNotice.ScaleGone,
        is SyncNotice.RubricIsBack,
        -> Res.string.sync_changes_icon_rubric
        is SyncNotice.ClassIsBack -> Res.string.sync_changes_icon_class
        is SyncNotice.NotAccepted -> Res.string.sync_changes_icon_problem
    },
)
