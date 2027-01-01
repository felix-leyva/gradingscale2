package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.features.account.status.PauseCard
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlin.time.Duration

/**
 * Worst first, as on the button. Null where nothing may be said: "synced" is for the look card while there is something to
 * look at, and is not said at all while the list cannot be read (`thingsToLookAt` null), which could hide a refused row.
 */
internal fun panelStateCardOf(
    isDeletionOpen: Boolean,
    isExpired: Boolean,
    sync: SyncStatus,
    setup: SyncSetupState,
    lastSyncedAgo: Duration?,
    thingsToLookAt: Int?,
): PanelStateCard? {
    val pause = PauseCard.of(sync.phase)
    return when {
        isDeletionOpen || pause == PauseCard.FinishDeletion -> PanelStateCard.DeletionOpen
        isExpired || pause == PauseCard.SignInAgain -> PanelStateCard.Expired(sync.waitingChanges)
        pause == PauseCard.Update -> PanelStateCard.UpdateNeeded(sync.waitingChanges)
        sync.phase == SyncPhase.Paused(SyncPause.EMAIL_NOT_CONFIRMED) -> PanelStateCard.EmailNotConfirmed
        setup.asksForTermsOnly() -> PanelStateCard.TermsNotAccepted
        setup != SyncSetupState.Done && setup !is SyncSetupState.SettingUp -> PanelStateCard.NotStarted
        else -> when (sync.phase) {
            SyncPhase.Off -> null
            SyncPhase.Offline -> PanelStateCard.Offline(sync.waitingChanges)
            is SyncPhase.Paused -> PanelStateCard.Paused
            SyncPhase.Syncing -> PanelStateCard.Syncing(sync.waitingChanges)
            SyncPhase.Synced -> syncedCard(setup, lastSyncedAgo, sync.waitingChanges, thingsToLookAt)
        }
    }
}

/** With data of another account to replace, closing the panel brings back that question and not the terms. */
private fun SyncSetupState.asksForTermsOnly(): Boolean =
    ((this as? SyncSetupState.Asks)?.question as? SyncSetupQuestion.AcceptTerms)?.let { it.after == null } == true

/** While the first sync runs, an idle moment does not mean that everything is there. */
private fun syncedCard(setup: SyncSetupState, lastSyncedAgo: Duration?, waiting: Int, thingsToLookAt: Int?): PanelStateCard? =
    when {
        setup is SyncSetupState.SettingUp -> PanelStateCard.Syncing(waiting)
        thingsToLookAt == 0 -> PanelStateCard.Synced(lastSyncedAgo)
        else -> null
    }
