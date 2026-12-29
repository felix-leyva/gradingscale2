package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either

/**
 * The sign-out of the sheet which asks what happens to the data. It first gives waiting changes a few seconds to reach the
 * server and takes this device out of the account's list. SignOutUseCase stays the way out of a question and of an unconfirmed
 * address: there nothing was synced, so there is nothing to choose.
 */
fun interface SignOutOfDeviceUseCase {
    /** Not cancelled with its caller. Left: still signed in and nothing removed. */
    suspend operator fun invoke(data: SignOutData): Either<SignOutProblem, SignOutResult>
}
