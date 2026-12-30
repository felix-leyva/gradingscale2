package de.felixlf.gradingscale2.features.account.status

import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIState
import de.felixlf.gradingscale2.entities.features.account.status.SyncMark
import de.felixlf.gradingscale2.uicomponents.account.AccountIndicator

internal fun AccountStatusUIState.indicator(): AccountIndicator = when (this) {
    AccountStatusUIState.Restoring -> AccountIndicator.Unknown
    AccountStatusUIState.SignedOut -> AccountIndicator.SignedOut
    is AccountStatusUIState.SignedIn -> mark.indicator()
    is AccountStatusUIState.Expired -> AccountIndicator.Expired
    is AccountStatusUIState.DeletionOpen -> AccountIndicator.DeletionOpen
}

private fun SyncMark.indicator(): AccountIndicator = when (this) {
    SyncMark.UpdateNeeded -> AccountIndicator.UpdateNeeded
    SyncMark.EmailNotConfirmed -> AccountIndicator.EmailNotConfirmed
    SyncMark.ToLookAt -> AccountIndicator.ToLookAt
    SyncMark.Offline -> AccountIndicator.Offline
    SyncMark.Paused -> AccountIndicator.Paused
    SyncMark.Syncing -> AccountIndicator.Syncing
    SyncMark.Synced -> AccountIndicator.Synced
    SyncMark.None -> AccountIndicator.SignedIn
}

internal fun AccountStatusUIState.initial(): String? = when (this) {
    AccountStatusUIState.Restoring, AccountStatusUIState.SignedOut -> null
    is AccountStatusUIState.SignedIn -> initial
    is AccountStatusUIState.Expired -> initial
    is AccountStatusUIState.DeletionOpen -> initial
}
