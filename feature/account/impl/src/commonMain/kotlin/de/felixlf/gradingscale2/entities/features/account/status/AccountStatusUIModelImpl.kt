package de.felixlf.gradingscale2.entities.features.account.status

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.getOpenDeletion
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

internal class AccountStatusUIModelImpl(
    override val scope: CoroutineScope,
    accountService: AccountService,
    deletionDao: AccountDeletionDao,
    localData: LocalDataDao,
) : AccountStatusUIModel {
    override val uiState: StateFlow<AccountStatusUIState> =
        combine(accountService.session, deletionDao.getOpenDeletion(localData).catch { emit(null) }) { session, pending ->
            pending?.let { deletionOf(it, session) } ?: statusOf(session)
        }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), statusOf(accountService.session.value))

    override fun sendCommand(command: Nothing) = Unit

    private fun statusOf(session: AccountSession): AccountStatusUIState = when (session) {
        AccountSession.Restoring -> AccountStatusUIState.Restoring
        AccountSession.SignedOut -> AccountStatusUIState.SignedOut
        is AccountSession.SignedIn -> AccountStatusUIState.SignedIn(initialOf(session.account))
        is AccountSession.SignInExpired -> AccountStatusUIState.Expired(session.account?.let(::initialOf))
    }

    private fun deletionOf(pending: PendingAccountDeletion, session: AccountSession): AccountStatusUIState? =
        noticeOf(pending, session)?.let { AccountStatusUIState.DeletionOpen(session.account?.let(::initialOf), it) }

    /** Null where the window would have nothing to offer: signed out before the account was touched, or another account. */
    private fun noticeOf(pending: PendingAccountDeletion, session: AccountSession): DeletionNotice? {
        val isOwn = session.account?.uid == pending.uid
        val mayBeGone = pending.stage == AccountDeletionStage.AccountRequested && session == AccountSession.SignedOut
        return when {
            pending.stage == AccountDeletionStage.Local && !isOwn -> DeletionNotice.DataLeft
            isOwn || mayBeGone -> DeletionNotice.AccountNotDeleted
            else -> null
        }
    }

    private val AccountSession.account: Account?
        get() = when (this) {
            is AccountSession.SignedIn -> account
            is AccountSession.SignInExpired -> account
            AccountSession.Restoring, AccountSession.SignedOut -> null
        }

    private fun initialOf(account: Account): String? = account.email?.trim()?.firstOrNull()?.uppercase()

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
