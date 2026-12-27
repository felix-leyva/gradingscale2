package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.LocalDataDao

internal class GetDeletionOverviewUseCaseImpl(
    private val localData: LocalDataDao,
) : GetDeletionOverviewUseCase {
    override suspend fun invoke(uid: String): Option<DeletionOverview> = localData.getOverview().map { counts ->
        val owner = when (counts.syncedUid) {
            null -> LocalDataOwner.NoAccount
            uid -> LocalDataOwner.ThisAccount
            else -> LocalDataOwner.OtherAccount
        }
        DeletionOverview(counts, owner)
    }
}
