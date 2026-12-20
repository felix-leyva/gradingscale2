package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository

internal class SetGradingAxesSwappedUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
) : SetGradingAxesSwappedUseCase {
    override suspend fun invoke(swapped: Boolean): Option<Unit> = preferencesRepository.setGradingAxesSwapped(swapped)
}
