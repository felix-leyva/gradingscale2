package de.felixlf.gradingscale2.features.account.status

import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIState
import de.felixlf.gradingscale2.uicomponents.account.AccountIndicator

internal fun AccountStatusUIState.indicator(): AccountIndicator = when (this) {
    AccountStatusUIState.Restoring -> AccountIndicator.Unknown
    AccountStatusUIState.SignedOut -> AccountIndicator.SignedOut
    is AccountStatusUIState.SignedIn -> AccountIndicator.SignedIn
    is AccountStatusUIState.Expired -> AccountIndicator.Expired
    is AccountStatusUIState.DeletionOpen -> AccountIndicator.DeletionOpen
}

internal fun AccountStatusUIState.initial(): String? = when (this) {
    AccountStatusUIState.Restoring, AccountStatusUIState.SignedOut -> null
    is AccountStatusUIState.SignedIn -> initial
    is AccountStatusUIState.Expired -> initial
    is AccountStatusUIState.DeletionOpen -> initial
}
