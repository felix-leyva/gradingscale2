package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.AccountService

/** The stored question what happens to the data of an account that was deleted on another device. */
internal class DeletedElsewhereQuestion(
    private val accounts: AccountService,
    private val localData: LocalDataDao,
    private val record: DeletionRecord,
) {
    /**
     * Call it only on proof that [uid] is gone, with the session from [before] the server was asked. True if the question is
     * stored now. Asks everything again, because all of it can have changed during the request.
     */
    suspend fun store(uid: String, before: AccountSession): Boolean = record.exclusively {
        val pending = record.read().getOrElse { return@exclusively false }
        val isOwner = localData.getOverview().getOrNull()?.syncedUid == uid
        when {
            !isStillAbout(uid, before) -> false
            pending != null -> pending.isDeletedElsewhere && pending.uid == uid
            else -> isOwner && record.store(questionOf(uid))
        }
    }

    /** For a completed sign-in or the word of the server: the account exists, so the question was wrong. */
    suspend fun withdraw(uid: String): Unit = record.exclusively {
        val pending = record.read().getOrNull()
        val isAbout = pending != null && pending.isDeletedElsewhere && pending.uid == uid
        if (isAbout && accounts.session.value.signedInUid == uid) record.store(null)
    }

    /** Who has signed in since the server was asked has shown that the account exists. */
    private fun isStillAbout(uid: String, before: AccountSession): Boolean {
        val session = accounts.session.value
        val hasSignedInSince = before.signedInUid == null && session.signedInUid != null
        return session.knownUid == uid && !hasSignedInSince
    }

    private fun questionOf(uid: String) = PendingAccountDeletion(
        uid = uid,
        removesLocalData = false,
        stage = AccountDeletionStage.Local,
        isDeletedElsewhere = true,
    )
}
