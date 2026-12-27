package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage

internal class FinishLocalDeletionUseCaseImpl(
    private val record: DeletionRecord,
    private val steps: LocalDeletionSteps,
) : FinishLocalDeletionUseCase {
    override suspend fun invoke(removesLocalData: Boolean): LocalDeletionResult = record.exclusively {
        val pending = record.read().getOrElse { return@exclusively LocalDeletionResult.Failed }
        when {
            pending?.stage == AccountDeletionStage.Local -> steps.finish(pending, removesLocalData)
            // The start job was faster with "keep". Without a record nothing may be removed.
            pending == null && !removesLocalData -> LocalDeletionResult.Done
            else -> LocalDeletionResult.Failed
        }
    }
}
