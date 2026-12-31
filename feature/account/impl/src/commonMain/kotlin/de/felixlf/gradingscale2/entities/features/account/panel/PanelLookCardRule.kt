package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere

internal fun panelLookCardOf(changes: List<SyncChange>, isSynced: Boolean): PanelLookCard? {
    val toLookAt = changes.filter { it.isToLookAt }
    if (toLookAt.isEmpty()) return null
    return PanelLookCard(
        count = toLookAt.size,
        saysSynced = isSynced && toLookAt.none { it.notice is SyncNotice.NotAccepted },
        isAboutOtherDevice = toLookAt.all { it.notice.isEditOfBoth() },
    )
}

/**
 * Whether "another device changed or deleted something you also changed" is true for it. Not for grades set aside or levels
 * and scales which went, where this device need not have changed anything, nor for a row the server refused.
 */
private fun SyncNotice.isEditOfBoth(): Boolean = when (this) {
    is SyncNotice.DeletedElsewhere -> lostGrades > 0 || otherLostChanges > 0
    is SyncNotice.RubricCombined, is SyncNotice.ClassIsBack -> true
    // UNKNOWN: a third device can have deleted what this one never touched
    is SyncNotice.RubricIsBack -> deleted != DeletedWhere.UNKNOWN
    is SyncNotice.GradesSetAside, is SyncNotice.LevelsGone, is SyncNotice.ScaleGone, is SyncNotice.NotAccepted -> false
}
