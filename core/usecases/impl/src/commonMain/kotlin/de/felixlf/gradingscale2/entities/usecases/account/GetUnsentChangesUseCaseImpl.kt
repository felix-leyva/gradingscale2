package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.repositories.retryTransientErrors
import kotlinx.coroutines.flow.Flow

internal class GetUnsentChangesUseCaseImpl(
    private val localData: LocalDataDao,
) : GetUnsentChangesUseCase {
    override fun invoke(): Flow<Int> = localData.observeUnsentChanges().retryTransientErrors("unsent changes")
}
