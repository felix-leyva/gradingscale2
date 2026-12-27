package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer

internal class CancelDeletionUseCaseImpl(
    private val server: AccountDeletionServer,
    private val record: DeletionRecord,
) : CancelDeletionUseCase {
    override suspend fun invoke(): CancelDeletionResult = record.exclusively {
        val pending = record.read().getOrNull()
        when (pending?.stage) {
            null -> CancelDeletionResult.Unknown
            AccountDeletionStage.Online -> cancel(pending)
            else -> CancelDeletionResult.TooLate
        }
    }

    private suspend fun cancel(pending: PendingAccountDeletion): CancelDeletionResult {
        val isMarked = server.isMarked(pending.uid).getOrElse { return CancelDeletionResult.Unknown }
        return when {
            isMarked -> CancelDeletionResult.TooLate
            record.store(null) -> CancelDeletionResult.Cancelled
            else -> CancelDeletionResult.Unknown
        }
    }
}
