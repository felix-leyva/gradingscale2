package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.network.AccountService

internal class ConfirmAccountGoneUseCaseImpl(
    private val accounts: AccountService,
    private val record: DeletionRecord,
) : ConfirmAccountGoneUseCase {
    override suspend fun invoke(): Option<Unit> = record.exclusively {
        option {
            val pending = ensureNotNull(record.read().bind())
            ensure(accounts.session.value.isLostFor(pending))
            ensure(record.store(pending.copy(stage = AccountDeletionStage.Local)))
        }
    }
}
