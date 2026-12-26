package de.felixlf.gradingscale2.entities.features.account.status

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

internal class AccountStatusUIModelImpl(
    override val scope: CoroutineScope,
    accountService: AccountService,
) : AccountStatusUIModel {
    override val uiState: StateFlow<AccountStatusUIState> = accountService.session
        .map(::statusOf)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), statusOf(accountService.session.value))

    override fun sendCommand(command: Nothing) = Unit

    private fun statusOf(session: AccountSession): AccountStatusUIState = when (session) {
        AccountSession.Restoring -> AccountStatusUIState.Restoring
        AccountSession.SignedOut -> AccountStatusUIState.SignedOut
        is AccountSession.SignedIn -> AccountStatusUIState.SignedIn(initialOf(session.account))
        is AccountSession.SignInExpired -> AccountStatusUIState.Expired(session.account?.let(::initialOf))
    }

    private fun initialOf(account: Account): String? = account.email?.trim()?.firstOrNull()?.uppercase()

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
