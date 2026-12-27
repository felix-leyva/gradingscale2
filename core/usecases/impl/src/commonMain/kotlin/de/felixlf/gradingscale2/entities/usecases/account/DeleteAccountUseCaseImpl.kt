package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer

internal class DeleteAccountUseCaseImpl(
    private val server: AccountDeletionServer,
    private val accounts: AccountService,
    private val record: DeletionRecord,
    private val steps: AccountDeletionSteps,
    private val localData: LocalDataDao,
) : DeleteAccountUseCase {
    override suspend fun invoke(removesLocalData: Boolean, proof: SignInProof?): Either<DeleteAccountProblem, Unit> = either {
        val uid = accounts.session.value.signedInUid
        ensure(server.isConfigured) { withoutProof(uid, ConfirmSignInError.Failed(AccountError.Unexpected("deletion-unavailable"))) }
        // Nothing that suspends may come before it: a browser opens the pop-up only directly from the click.
        if (proof != null) accounts.confirmSignIn(proof).mapLeft { withoutProof(uid, it) }.bind()
        record.exclusively { goOn(removesLocalData, confirmedUid = uid.takeIf { proof != null }) }.bind()
    }

    /** "Nothing has changed" would be untrue while an earlier try is unfinished. */
    private suspend fun withoutProof(uid: String?, cause: ConfirmSignInError): DeleteAccountProblem {
        val stored = record.read().getOrElse { return DeleteAccountProblem.NeedsProof(cause) }
        return when {
            stored == null || (uid != null && stored.uid != uid) -> DeleteAccountProblem.NotStarted(cause)
            uid == null && stored.stage == AccountDeletionStage.Local -> DeleteAccountProblem.EarlierDataFirst
            else -> DeleteAccountProblem.NeedsProof(cause)
        }
    }

    private suspend fun goOn(removesLocalData: Boolean, confirmedUid: String?): Either<DeleteAccountProblem, Unit> = either {
        val stored = record.read().getOrElse { raise(DeleteAccountProblem.NotStored) }
        val uid = ensureNotNull(accounts.session.value.signedInUid) { withoutUser(stored) }
        val isConfirmed = uid == confirmedUid
        ensure(stored?.stage != AccountDeletionStage.Local || (isConfirmed && stored.uid == uid)) { DeleteAccountProblem.EarlierDataFirst }
        // A confirmed sign-in at Local: "The account is already deleted" was wrong, so it is deleted from the start.
        val own = stored?.takeIf { it.uid == uid && it.stage != AccountDeletionStage.Local }
        if (own == null && !isConfirmed) ensureMarked(uid).bind()

        val pending = own?.copy(removesLocalData = removesLocalData) ?: newDeletion(uid, removesLocalData).bind()
        ensure(pending == stored || record.store(pending)) { DeleteAccountProblem.NotStored }
        steps.run(pending).bind()
    }

    /** Without a proof only a deletion that was begun, here or on another device, may go on. */
    private suspend fun ensureMarked(uid: String): Either<DeleteAccountProblem, Unit> = either {
        val isMarked = server.isMarked(uid).mapLeft { DeleteAccountProblem.Unfinished(it.toAccountError()) }.bind()
        ensure(isMarked) { DeleteAccountProblem.NeedsProof(cause = null) }
    }

    private suspend fun newDeletion(
        uid: String,
        removesLocalData: Boolean,
    ): Either<DeleteAccountProblem, PendingAccountDeletion> = either {
        ensure(localData.forgetRemoval().isSome()) { DeleteAccountProblem.NotStored }
        PendingAccountDeletion(uid, removesLocalData, AccountDeletionStage.Online)
    }

    /** A user who is missing proves nothing before Local: the login may only be revoked. */
    private fun withoutUser(stored: PendingAccountDeletion?): DeleteAccountProblem {
        val error = if (accounts.session.value is AccountSession.SignInExpired) AccountError.SessionExpired else AccountError.NotSignedIn
        return when (stored?.stage) {
            null -> DeleteAccountProblem.NotStarted(ConfirmSignInError.Failed(error))
            AccountDeletionStage.Local -> DeleteAccountProblem.EarlierDataFirst
            else -> DeleteAccountProblem.Unfinished(error)
        }
    }
}
