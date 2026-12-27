package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Some
import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import kotlinx.coroutines.flow.first

internal class GetUnfinishedDeletionUseCaseImpl(
    private val server: AccountDeletionServer,
    private val accounts: AccountService,
    private val record: DeletionRecord,
    private val localData: LocalDataDao,
) : GetUnfinishedDeletionUseCase {
    override suspend fun invoke(): UnfinishedDeletion? {
        val pending = record.read().getOrNull()
        if (pending?.stage == AccountDeletionStage.Local) return openQuestionOf(pending)
        val session = accounts.session.first { it !is AccountSession.Restoring }
        val uid = session.signedInUid
        return when {
            uid != null -> ofSignedIn(uid, pending?.takeIf { it.uid == uid })
            pending != null && session.isLostFor(pending) -> UnfinishedDeletion.SignInLost(pending.uid)
            else -> null
        }
    }

    /** After a committed removal nothing is open: the next start only clears up. */
    private suspend fun openQuestionOf(pending: PendingAccountDeletion): UnfinishedDeletion? =
        UnfinishedDeletion.LocalData(pending.uid).takeUnless { localData.endRemoval(pending.uid) == Some(true) }

    /** The marker also counts without a record: it can be from another device, or a cancelled request that arrived late. */
    private suspend fun ofSignedIn(uid: String, pending: PendingAccountDeletion?): UnfinishedDeletion? {
        val isMarked = server.isMarked(uid).getOrElse { false }
        if (!isMarked && pending == null) return null
        return UnfinishedDeletion.Account(
            removesLocalData = pending?.removesLocalData ?: false,
            canCancel = !isMarked && pending?.stage == AccountDeletionStage.Online,
        )
    }
}
