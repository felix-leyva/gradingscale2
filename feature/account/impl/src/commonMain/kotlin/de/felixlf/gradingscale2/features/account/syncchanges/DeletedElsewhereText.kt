package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_deleted_on
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_grade_count
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_lost_both
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_lost_changes
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_lost_grades
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_other_change_count
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Where it was deleted, and what of this device went with it. Never "0 grades". */
@Composable
internal fun SyncNotice.DeletedElsewhere.text(): String =
    listOfNotNull(stringResource(Res.string.sync_changes_deleted_on, deviceName()), lostWork()).joinToString(" ")

@Composable
private fun SyncNotice.DeletedElsewhere.lostWork(): String? = when {
    lostGrades > 0 && otherLostChanges > 0 -> stringResource(
        Res.string.sync_changes_lost_both,
        pluralStringResource(Res.plurals.sync_changes_grade_count, lostGrades, lostGrades),
        pluralStringResource(Res.plurals.sync_changes_other_change_count, otherLostChanges, otherLostChanges),
    )
    lostGrades > 0 -> pluralStringResource(Res.plurals.sync_changes_lost_grades, lostGrades, lostGrades)
    otherLostChanges > 0 -> pluralStringResource(Res.plurals.sync_changes_lost_changes, otherLostChanges, otherLostChanges)
    else -> null
}
