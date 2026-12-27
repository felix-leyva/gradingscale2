package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.network.AccountService

internal class SignOutUseCaseImpl(
    private val accounts: AccountService,
    private val record: DeletionRecord,
) : SignOutUseCase {
    override suspend fun invoke(): Either<AccountError, Unit> = record.exclusively {
        either {
            ensure(takeRequestBack()) { AccountError.Unexpected("not-stored") }
            accounts.signOut().bind()
        }
    }

    private suspend fun takeRequestBack(): Boolean = record.read().isSome { pending ->
        pending?.stage != AccountDeletionStage.AccountRequested ||
            record.store(pending.copy(stage = AccountDeletionStage.Account))
    }
}
