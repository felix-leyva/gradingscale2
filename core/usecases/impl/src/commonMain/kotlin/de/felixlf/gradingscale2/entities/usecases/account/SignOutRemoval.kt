package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.Option
import arrow.core.getOrElse
import arrow.core.raise.either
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
    /** Whether [remove] would find the data of [uid] and no open deletion. It asks both again. */
    suspend fun isAllowedFor(uid: String): Either<SignOutProblem, Boolean> = either {
        val overview = ensureNotNull(localData.getOverview().getOrNull()) { unknown("owner-unknown") }
        overview.syncedUid == uid && hasNoOpenDeletion()
    }

    /** What only this device has, asked while the teacher is still signed in. The removal checks it again, in its transaction. */
    suspend fun localLoss(): Either<SignOutProblem, SignOutLoss> = either {
        val unsent = Option.catch { ReadCap.firstOf(localData.observeUnsentChanges()) }.getOrElse { null }
        val hasOldAppData = localData.hasUnimportedOldData().getOrNull()
        SignOutLoss(
            unsentChanges = ensureNotNull(unsent) { unknown("unsent-unknown") },
            hasOldAppData = ensureNotNull(hasOldAppData) { unknown("old-data-unknown") },
        )
    }

    private fun unknown(what: String) = SignOutProblem.NotSignedOut(AccountError.Unexpected(what))

    /** [uid] is the account that was signed out. */
    suspend fun remove(uid: String, accepted: SignOutLoss): SignOutResult = record.exclusively {
        if (!hasNoOpenDeletion()) return@exclusively SignOutResult.DataKept
        val removal = localData.removeAfterSignOut(uid, accepted.unsentChanges, losesOldData = accepted.hasOldAppData)
        if (removal.getOrNull() != SignedOutRemoval.Removed) return@exclusively SignOutResult.DataKept
        clearUp()
        SignOutResult.Done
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
