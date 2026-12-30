package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.LocalDataDao

internal class GetDeletionOverviewUseCaseImpl(
    private val localData: LocalDataDao,
    private val ownScalesCounter: OwnScalesCounter,
) : GetDeletionOverviewUseCase {
    override suspend fun invoke(uid: String): Option<DeletionOverview> = option {
        val counts = localData.getOverview().bind()
        val owner = when (counts.syncedUid) {
            null -> LocalDataOwner.NoAccount
            uid -> LocalDataOwner.ThisAccount
            else -> LocalDataOwner.OtherAccount
        }
        // Unknown counts as unreadable: a removal would take something the teacher was not told of.
        val hasOldAppData = localData.hasUnimportedOldData().bind()
        DeletionOverview(counts, ownScalesCounter.count().bind(), owner, hasOldAppData)
    }
}
