package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.Option
import arrow.core.getOrElse
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.isOnlyClearUpLeft
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import de.felixlf.gradingscale2.entities.repositories.ReadCap

/** The part of a sign-out with "remove" that concerns the data on this device. Whatever cannot be told keeps the data. */
internal class SignOutRemoval(
    private val localData: LocalDataDao,
    private val record: DeletionRecord,
    private val clearUp: RemovalClearUp,
) {
    /** Asked while the teacher is still signed in. The removal checks the number again, in its transaction. */
    suspend fun ensureConfirmed(confirmedUnsent: Int): Either<SignOutProblem, Unit> = either {
        val unsent = Option.catch { ReadCap.firstOf(localData.observeUnsentChanges()) }.getOrElse { null }
        ensureNotNull(unsent) { SignOutProblem.NotSignedOut(AccountError.Unexpected("unsent-unknown")) }
        ensure(unsent <= confirmedUnsent) { SignOutProblem.UnsentChanges(unsent) }
    }

    /** [uid] is the account that was signed out, null if nobody can tell. */
    suspend fun remove(uid: String?, confirmedUnsent: Int): SignOutResult = record.exclusively {
        when {
            uid == null || !hasNoOpenDeletion() -> SignOutResult.DataKept
            localData.removeAfterSignOut(uid, confirmedUnsent).getOrNull() != SignedOutRemoval.Removed -> SignOutResult.DataKept
            else -> SignOutResult.Done.also { clearUp() }
        }
    }

    /** While an account is being deleted on this device, that window owns the data. */
    private suspend fun hasNoOpenDeletion(): Boolean =
        record.read().isSome { pending -> pending == null || localData.isOnlyClearUpLeft(pending) }

    /** The data is gone already. The scale list creates missing shipped scales itself, and old copies are retried at a start. */
    private suspend fun clearUp() {
        clearUp.run()
        localData.endSignOutRemoval()
    }
}
