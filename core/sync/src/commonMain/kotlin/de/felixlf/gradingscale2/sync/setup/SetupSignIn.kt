package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner

/** What the first sign-in follows. Another value ends what runs for the one before, also a question. */
internal data class SetupSignIn(
    val situation: SetupSituation,
    val accountUid: String?,
    val ownerUid: String?,
) {
    /** Whether a question can be open, which an answer may close. */
    val canAsk: Boolean = situation is SetupSituation.LooksAtAccount || situation == SetupSituation.DataOfOtherAccount

    companion object {
        fun of(isDeletionPending: Boolean, owner: SyncOwner, session: AccountSession): SetupSignIn = SetupSignIn(
            situation = SetupSituation.of(isDeletionPending, owner, session),
            accountUid = accountOf(session)?.uid,
            ownerUid = owner.uid,
        )

        fun accountOf(session: AccountSession): Account? = when (session) {
            is AccountSession.SignedIn -> session.account
            is AccountSession.SignInExpired -> session.account
            AccountSession.Restoring, AccountSession.SignedOut -> null
        }
    }
}
