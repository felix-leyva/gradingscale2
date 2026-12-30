package de.felixlf.gradingscale2.entities.features.account.status

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.getOpenDeletion
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.notice.toSyncChanges
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
internal class AccountStatusUIModelImpl(
    override val scope: CoroutineScope,
    accountService: AccountService,
    deletionDao: AccountDeletionDao,
    localData: LocalDataDao,
    syncService: SyncService,
    syncNotices: SyncNotices,
) : AccountStatusUIModel {
    /** Only read while an account syncs. Null: the notices cannot be read. */
    private val hasThingsToLookAt: Flow<Boolean?> = syncService.status
        .map { it.phase != SyncPhase.Off }
        .distinctUntilChanged()
        .flatMapLatest { syncs -> if (syncs) thingsToLookAtOf(syncNotices) else flowOf(false) }

    override val uiState: StateFlow<AccountStatusUIState> = combine(
        accountService.session,
        deletionDao.getOpenDeletion(localData).catch { emit(null) },
        syncService.status,
        hasThingsToLookAt,
    ) { session, pending, sync, toLookAt ->
        pending?.let { deletionOf(it, session) } ?: statusOf(session, sync, toLookAt)
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        // Each list opens with a model of its own, so the badge and the update card must not wait for the first emission.
        // The notices cannot be read without waiting: unknown until then, so "synced" is not said too early.
        initialValue = statusOf(accountService.session.value, syncService.status.value, hasThingsToLookAt = null),
    )

    override fun sendCommand(command: Nothing) = Unit

    private fun thingsToLookAtOf(notices: SyncNotices): Flow<Boolean?> = notices.observe()
        .map<ImmutableList<SyncNotice>, Boolean?> { list -> list.toSyncChanges().any { it.isToLookAt } }
        .catch { emit(null) }

    private fun statusOf(session: AccountSession, sync: SyncStatus, hasThingsToLookAt: Boolean?): AccountStatusUIState =
        when (session) {
            AccountSession.Restoring -> AccountStatusUIState.Restoring
            AccountSession.SignedOut -> AccountStatusUIState.SignedOut
            is AccountSession.SignedIn -> signedInStatusOf(session.account, sync, hasThingsToLookAt)
            is AccountSession.SignInExpired -> AccountStatusUIState.Expired(session.account?.let(::initialOf), sync.waitingChanges)
        }

    /** The server can know before the session does that the account is gone or the sign-in no longer valid. */
    private fun signedInStatusOf(account: Account, sync: SyncStatus, hasThingsToLookAt: Boolean?): AccountStatusUIState =
        when (PauseCard.of(sync.phase)) {
            // Without a record of a deletion nobody knows how far it got: never "was deleted".
            PauseCard.FinishDeletion ->
                AccountStatusUIState.DeletionOpen(initialOf(account), DeletionNotice.AccountNotDeleted)
            PauseCard.SignInAgain -> AccountStatusUIState.Expired(initialOf(account), sync.waitingChanges)
            PauseCard.Update, null -> AccountStatusUIState.SignedIn(
                initial = initialOf(account),
                mark = syncMarkOf(account, sync.phase, hasThingsToLookAt),
                waitingChanges = sync.waitingChanges,
            )
        }

    private fun deletionOf(pending: PendingAccountDeletion, session: AccountSession): AccountStatusUIState? =
        noticeOf(pending, session)?.let { AccountStatusUIState.DeletionOpen(session.account?.let(::initialOf), it) }

    /** Null where the window would have nothing to offer: signed out before the account was touched, or another account. */
    private fun noticeOf(pending: PendingAccountDeletion, session: AccountSession): DeletionNotice? {
        val isOwn = session.account?.uid == pending.uid
        val mayBeGone = pending.stage == AccountDeletionStage.AccountRequested && session == AccountSession.SignedOut
        return when {
            // The server has said that this account is gone, whatever is left of its sign-in.
            pending.isDeletedElsewhere -> DeletionNotice.DataLeft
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
