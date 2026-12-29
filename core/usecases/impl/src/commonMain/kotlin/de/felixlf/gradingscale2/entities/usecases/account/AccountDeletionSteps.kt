package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer

/**
 * The steps that cannot be taken back, in their order (architecture §13.3 in gradingscale2design): marker, online data, account.
 * Each stage is stored only after the step before it was confirmed. The account goes last, because nobody can remove the data
 * without it. Call it inside [DeletionRecord.exclusively].
 */
internal class AccountDeletionSteps(
    private val server: AccountDeletionServer,
    private val accounts: AccountService,
    private val record: DeletionRecord,
    private val sharing: StopSharingStep,
) {
    /** From the stage of [pending] on. Right only if the account is gone. */
    suspend fun run(pending: PendingAccountDeletion): Either<DeleteAccountProblem, Unit> = when (pending.stage) {
        AccountDeletionStage.Online -> either {
            deleteOnlineData(pending).bind()
            deleteAccount(pending).bind()
        }
        AccountDeletionStage.Account, AccountDeletionStage.AccountRequested -> deleteAccount(pending)
        AccountDeletionStage.Local -> Unit.right()
    }

    /** The shared items go between the two requests: the marker already keeps every device from sharing again. */
    private suspend fun deleteOnlineData(pending: PendingAccountDeletion): Either<DeleteAccountProblem, Unit> = either {
        server.mark(pending.uid).mapLeft { unfinished(it.toAccountError()) }.bind()
        sharing.run(pending.uid, pending.shares).bind()
        server.deleteData(pending.uid).mapLeft { unfinished(it.toAccountError()) }.bind()
        ensureStored(pending, AccountDeletionStage.Account).bind()
    }

    private suspend fun deleteAccount(pending: PendingAccountDeletion): Either<DeleteAccountProblem, Unit> = either {
        ensure(accounts.session.value.signedInUid == pending.uid) { unfinished(AccountError.SessionExpired) }
        ensureStored(pending, AccountDeletionStage.AccountRequested).bind()
        accounts.deleteAccount(pending.uid).mapLeft { afterFailedCall(pending, it) }.bind()
        ensureStored(pending, AccountDeletionStage.Local).bind()
    }

    /** Only a clear "no" takes the stage back. If that is not stored, the next try just makes the same call again. */
    private suspend fun afterFailedCall(pending: PendingAccountDeletion, error: DeleteAccountError): DeleteAccountProblem {
        if (error !is DeleteAccountError.Unclear) record.store(pending.copy(stage = AccountDeletionStage.Account))
        return when (error) {
            DeleteAccountError.NeedsFreshSignIn -> DeleteAccountProblem.NeedsProof(cause = null, settledShares = pending.shares)
            is DeleteAccountError.Refused -> unfinished(error.error)
            is DeleteAccountError.Unclear -> unfinished(error.error)
        }
    }

    private suspend fun ensureStored(
        pending: PendingAccountDeletion,
        stage: AccountDeletionStage,
    ): Either<DeleteAccountProblem, Unit> =
        if (record.store(pending.copy(stage = stage))) Unit.right() else unfinished(AccountError.Unexpected("not-stored")).left()

    private fun unfinished(cause: AccountError): DeleteAccountProblem = DeleteAccountProblem.Unfinished(cause)
}
