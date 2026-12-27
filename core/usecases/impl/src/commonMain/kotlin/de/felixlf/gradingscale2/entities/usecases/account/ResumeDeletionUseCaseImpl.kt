package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.flow.first

internal class ResumeDeletionUseCaseImpl(
    private val accounts: AccountService,
    private val record: DeletionRecord,
    private val steps: LocalDeletionSteps,
) : ResumeDeletionUseCase {
    override suspend fun invoke() {
        val found = record.read().getOrNull() ?: return
        // The local part needs no session, so it does not wait for one either.
        if (found.stage != AccountDeletionStage.Local) accounts.session.first { it !is AccountSession.Restoring }
        record.exclusively { resume() }
    }

    private suspend fun resume() {
        val pending = record.read().getOrNull() ?: return
        when {
            pending.stage == AccountDeletionStage.Local -> steps.finishUnasked(pending)
            accounts.session.value.hasReplaced(pending) -> record.store(null)
        }
    }
}
