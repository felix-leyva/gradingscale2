package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.LocalDataDao

internal class GetDeletionOverviewUseCaseImpl(
    private val localData: LocalDataDao,
) : GetDeletionOverviewUseCase {
    override suspend fun invoke(uid: String): Option<DeletionOverview> = localData.getOverview().flatMap { counts ->
        val owner = when (counts.syncedUid) {
            null -> LocalDataOwner.NoAccount
            uid -> LocalDataOwner.ThisAccount
            else -> LocalDataOwner.OtherAccount
        }
        // Unknown counts as unreadable: a removal would take something the teacher was not told of.
        localData.hasUnimportedOldData().map { DeletionOverview(counts, owner, hasOldAppData = it) }
    }
}
