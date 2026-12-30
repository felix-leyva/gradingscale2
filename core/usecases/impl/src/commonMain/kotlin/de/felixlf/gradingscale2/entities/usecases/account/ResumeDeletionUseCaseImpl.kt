package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.flow.first

internal class ResumeDeletionUseCaseImpl(
    private val accounts: AccountService,
    private val record: DeletionRecord,
    private val steps: LocalDeletionSteps,
    private val localData: LocalDataDao,
    private val askWhetherGone: AskWhetherAccountIsGoneUseCase,
) : ResumeDeletionUseCase {
    override suspend fun invoke() {
        // A removal at a sign-out may have left old copies, and nothing else comes back to them.
        localData.endSignOutRemoval()
        val found = record.read().getOrNull() ?: return
        // The local part needs no session, so it does not wait for one either.
        if (found.stage != AccountDeletionStage.Local) accounts.session.first { it !is AccountSession.Restoring }
        if (found.isDeletedElsewhere) askAboutSignIn(found.uid)
        record.exclusively { resume() }
    }

    /**
     * A sign-in beside this question is one that could not be ended, or a new one, which shows that the question is wrong. Only
     * the server can tell, and without its answer the question stays.
     */
    private suspend fun askAboutSignIn(uid: String) {
        val session = accounts.session.first { it !is AccountSession.Restoring }
        if (session.signedInUid == uid) askWhetherGone()
    }

    private suspend fun resume() {
        val pending = record.read().getOrNull() ?: return
        when {
            pending.stage == AccountDeletionStage.Local -> steps.finishUnasked(pending)
            accounts.session.value.hasReplaced(pending) -> record.store(null)
        }
    }
}
