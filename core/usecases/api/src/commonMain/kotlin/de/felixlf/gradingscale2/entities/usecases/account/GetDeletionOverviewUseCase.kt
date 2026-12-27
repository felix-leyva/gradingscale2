package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option

/** What the window says about the data on this device; [invoke] takes the account that is being deleted. None = cannot be read. */
fun interface GetDeletionOverviewUseCase {
    suspend operator fun invoke(uid: String): Option<DeletionOverview>
}
