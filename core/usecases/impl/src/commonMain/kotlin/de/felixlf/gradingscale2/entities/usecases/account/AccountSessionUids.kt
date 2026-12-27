package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion

internal val AccountSession.signedInUid: String?
    get() = (this as? AccountSession.SignedIn)?.account?.uid

/** Another account was signed in since. The marker on the server is enough for this deletion's next sign-in. */
internal fun AccountSession.hasReplaced(pending: PendingAccountDeletion): Boolean {
    val uid = signedInUid ?: (this as? AccountSession.SignInExpired)?.account?.uid
    return uid != null && uid != pending.uid
}

/**
 * The deletion cannot go on without the teacher, who may know that the account is gone. After a sign-out only a deletion that
 * may have reached the account asks, else a teacher who just signed out would be bothered.
 */
internal fun AccountSession.isLostFor(pending: PendingAccountDeletion): Boolean = when (pending.stage) {
    AccountDeletionStage.Local -> false
    AccountDeletionStage.AccountRequested -> hasNoUser && !hasReplaced(pending)
    AccountDeletionStage.Online, AccountDeletionStage.Account ->
        this is AccountSession.SignInExpired && account?.uid == pending.uid
}

private val AccountSession.hasNoUser: Boolean
    get() = this is AccountSession.SignedOut || this is AccountSession.SignInExpired
