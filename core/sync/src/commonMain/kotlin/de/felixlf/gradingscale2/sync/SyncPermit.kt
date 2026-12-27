package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner

/**
 * Whether a worker may run. Decided from the database and the sign-in together: either alone could be another account's. The
 * deletion of an account goes before both, whoever is signed in.
 */
internal sealed interface SyncPermit {
    /**
     * Local only, signed out, or another account's data, about which #116 asks the teacher. Also while an account is being
     * deleted: it is not [Blocked], because the record can be of another account than the one that is signed in.
     */
    data object Off : SyncPermit

    data class Blocked(val reason: SyncPause) : SyncPermit

    data class Run(val uid: String, val deviceId: String) : SyncPermit

    companion object {
        fun of(isDeletionPending: Boolean, owner: SyncOwner, session: AccountSession): SyncPermit {
            if (isDeletionPending) return Off
            val uid = owner.uid ?: return Off
            val deviceId = owner.deviceId ?: return Off
            return when (session) {
                AccountSession.Restoring, AccountSession.SignedOut -> Off
                is AccountSession.SignInExpired -> ifExpired(uid, session.account)
                is AccountSession.SignedIn -> ifSignedIn(Run(uid, deviceId), session.account)
            }
        }

        /** Without an account nobody can tell whose sign-in it was; most likely the one of this data. */
        private fun ifExpired(uid: String, account: Account?): SyncPermit =
            if (account == null || account.uid == uid) Blocked(SyncPause.SIGN_IN_EXPIRED) else Off

        private fun ifSignedIn(run: Run, account: Account): SyncPermit = when {
            account.uid != run.uid -> Off
            account.provider == AccountProvider.Password && !account.isEmailConfirmed -> Blocked(SyncPause.EMAIL_NOT_CONFIRMED)
            else -> run
        }
    }
}
