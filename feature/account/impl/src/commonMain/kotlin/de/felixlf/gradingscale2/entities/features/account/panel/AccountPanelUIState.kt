package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.features.account.common.CallState
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** [account] is null until it is clear that the panel is the right window, and again once signed out: then only [signOut] shows. */
internal data class AccountPanelUIState(
    val account: PanelAccount? = null,
    val card: PanelStateCard? = null,
    val look: PanelLookCard? = null,
    /** This device first. */
    val devices: ImmutableList<PanelDevice> = persistentListOf(),
    /** "What sync changed" has lines, none of them new, so [look] does not lead there. */
    val hasSeenChangesOnly: Boolean = false,
    /** Null until the server says, and offline. */
    val sharedCount: Int? = null,
    /** Empty until the server says, and offline. */
    val signInMethods: ImmutableList<AccountProvider> = persistentListOf(),
    val canDeleteAccount: Boolean = false,
    /** "Sync now" was tapped and its round has not ended. */
    val isSyncing: Boolean = false,
    /** Null while nothing is asked about signing out. */
    val signOut: PanelSignOut? = null,
    /** Not on the server yet. */
    val waitingChanges: Int = 0,
) : CallState {
    /** By the session, or because sync found the sign-in expired. */
    val isExpired: Boolean = account?.isExpired == true || card is PanelStateCard.Expired
    val canSyncNow: Boolean =
        account != null && !isExpired && card !in setOf(PanelStateCard.DeletionOpen, PanelStateCard.TermsNotAccepted)
    val isShown: Boolean = account != null || signOut != null
    override val isBusy: Boolean = signOut?.isRunning == true
    override val browserCode: String? = null
}
