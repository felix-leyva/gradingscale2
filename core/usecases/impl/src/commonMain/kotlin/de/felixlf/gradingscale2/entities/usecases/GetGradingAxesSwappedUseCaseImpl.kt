package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import kotlinx.coroutines.flow.Flow

internal class GetGradingAxesSwappedUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
) : GetGradingAxesSwappedUseCase {
    override fun invoke(): Flow<Boolean> = preferencesRepository.getGradingAxesSwapped()
}
