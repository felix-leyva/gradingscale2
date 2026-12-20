package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository

internal class SetGradingAutoAdvanceUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
) : SetGradingAutoAdvanceUseCase {
    override suspend fun invoke(enabled: Boolean): Option<Unit> = preferencesRepository.setGradingAutoAdvance(enabled)
}
