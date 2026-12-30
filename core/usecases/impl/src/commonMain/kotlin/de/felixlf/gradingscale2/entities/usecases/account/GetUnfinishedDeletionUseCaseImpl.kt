package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.isOnlyClearUpLeft
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration

internal class GetUnfinishedDeletionUseCaseImpl(
    private val server: AccountDeletionServer,
    private val accounts: AccountService,
    private val record: DeletionRecord,
    private val localData: LocalDataDao,
) : GetUnfinishedDeletionUseCase {
    override suspend fun invoke(markerPatience: Duration): UnfinishedDeletion? {
        val pending = record.read().getOrNull()?.takeUnless { localData.isOnlyClearUpLeft(it) }
        if (pending?.stage == AccountDeletionStage.Local) {
            return UnfinishedDeletion.LocalData(pending.uid, pending.isDeletedElsewhere)
        }
        val session = accounts.session.first { it !is AccountSession.Restoring }
        val uid = session.signedInUid
        return when {
            uid != null -> ofSignedIn(uid, pending?.takeIf { it.uid == uid }, markerPatience)
            pending != null && session.isLostFor(pending) -> UnfinishedDeletion.SignInLost(pending.uid)
            else -> null
        }
    }

    /** The marker also counts without a record: it can be from another device, or a cancelled request that arrived late. */
    private suspend fun ofSignedIn(uid: String, pending: PendingAccountDeletion?, patience: Duration): UnfinishedDeletion? {
        val isMarked = withTimeoutOrNull(patience) { server.isMarked(uid).getOrNull() }
        if (isMarked != true && pending == null) return null
        return UnfinishedDeletion.Account(
            removesLocalData = pending?.removesLocalData ?: false,
            canCancel = canCancel(pending, isMarked),
            shares = pending?.shares,
            isSharesOpen = pending?.settledShares == null,
        )
    }

    /** A record past Online answers by itself. At Online only the marker can tell: null if it was not read. */
    private fun canCancel(pending: PendingAccountDeletion?, isMarked: Boolean?): Boolean? =
        if (pending?.stage == AccountDeletionStage.Online) isMarked?.not() else false
}
