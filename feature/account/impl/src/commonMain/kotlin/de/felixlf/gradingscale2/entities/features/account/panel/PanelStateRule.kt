package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlin.time.Instant

/** Everything the panel shows, from what is known at [now]. */
internal fun panelStateOf(
    session: AccountSession,
    deletion: PendingAccountDeletion?,
    sync: PanelSync,
    content: PanelContent,
    local: PanelLocal,
    now: Instant,
    canDeleteAccount: Boolean,
): AccountPanelUIState {
    val account = panelAccountOf(session)?.takeIf { local.isShown }
        // A removal goes on after the sign-out, and its answer is still to be read.
        ?: return AccountPanelUIState(signOut = local.signOut)
    val isDeletionOpen = local.isDeletionFound || deletion != null && deletion.uid == session.knownUid
    val changes = content.changes
    val card = panelStateCardOf(
        isDeletionOpen = isDeletionOpen,
        isExpired = account.isExpired,
        sync = sync.status,
        setup = sync.setup,
        lastSyncedAgo = sync.activity.lastSynced?.let { now - it },
        thingsToLookAt = changes?.count { it.isToLookAt },
    )
    val isSynced = sync.status.phase == SyncPhase.Synced && sync.setup == SyncSetupState.Done &&
        (card == null || card is PanelStateCard.Synced)
    return AccountPanelUIState(
        account = account,
        card = card,
        look = changes?.let { panelLookCardOf(it, isSynced) },
        devices = panelDevicesOf(content.devices, now),
        hasSeenChangesOnly = !changes.isNullOrEmpty() && changes.none { it.isToLookAt },
        sharedCount = local.sharedCount,
        signInMethods = local.signInMethods,
        canDeleteAccount = canDeleteAccount && !account.isExpired && card !is PanelStateCard.Expired && card != PanelStateCard.DeletionOpen,
        isSyncing = local.isSyncing,
        signOut = local.signOut,
        waitingChanges = sync.status.waitingChanges,
    )
}
