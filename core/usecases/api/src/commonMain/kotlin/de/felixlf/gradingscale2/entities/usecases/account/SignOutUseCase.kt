package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.account.AccountError

/**
 * Use it instead of AccountService.signOut: it waits for a running deletion and takes "the account may be gone" back, which
 * nobody could find out any more once signed out. Where the teacher chooses what happens to synced data, use
 * [SignOutOfDeviceUseCase].
 */
fun interface SignOutUseCase {
    /** Left: still signed in. */
    suspend operator fun invoke(): Either<AccountError, Unit>
}
