package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import kotlinx.coroutines.flow.Flow

internal class GetGradingAutoAdvanceUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
) : GetGradingAutoAdvanceUseCase {
    override fun invoke(): Flow<Boolean> = preferencesRepository.getGradingAutoAdvance()
}
