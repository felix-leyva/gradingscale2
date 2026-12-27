package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.sync.mayNotSyncYet

/**
 * What the sign-in and the database ask of the first sign-in, before any request: the table of the design's §9. Decided
 * again inside the transaction that takes the data over.
 */
internal sealed interface SetupSituation {
    /** Nobody is signed in, or an account is being deleted. */
    data object Off : SetupSituation

    data class Blocked(val reason: SyncPause) : SetupSituation

    /** No request, no owner and capture stays off until the address is confirmed. */
    data object WaitsForEmail : SetupSituation

    /** The data is this account's already: nothing to decide, the engine goes on. */
    data object Resumes : SetupSituation

    /** Asked before any request. */
    data object DataOfOtherAccount : SetupSituation

    /** Nobody owns the data: look at the account, then [needsAnswer]. */
    data class LooksAtAccount(val uid: String) : SetupSituation

    companion object {
        /** [isDeletionPending] is true too if the record cannot be read: an emptied account looks like a new one. */
        fun of(isDeletionPending: Boolean, owner: SyncOwner, session: AccountSession): SetupSituation {
            if (isDeletionPending) return Off
            return when (session) {
                AccountSession.Restoring, AccountSession.SignedOut -> Off
                is AccountSession.SignInExpired -> ifExpired(owner.uid, session.account)
                is AccountSession.SignedIn -> ifSignedIn(owner.uid, session.account)
            }
        }

        /** Without a question the two are combined: with data on one side only, nothing of the teacher can change. */
        fun needsAnswer(hasOwnDataHere: Boolean, accountHasData: Boolean): Boolean = hasOwnDataHere && accountHasData

        /** Without an account nobody can tell whose sign-in it was; most likely the one of this data. */
        private fun ifExpired(ownerUid: String?, account: Account?): SetupSituation =
            if (ownerUid != null && (account == null || account.uid == ownerUid)) {
                Resumes
            } else {
                Blocked(SyncPause.SIGN_IN_EXPIRED)
            }

        private fun ifSignedIn(ownerUid: String?, account: Account): SetupSituation = when {
            ownerUid == account.uid -> Resumes
            account.mayNotSyncYet -> WaitsForEmail
            ownerUid == null -> LooksAtAccount(account.uid)
            else -> DataOfOtherAccount
        }
    }
}
