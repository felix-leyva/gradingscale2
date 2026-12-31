package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import de.felixlf.gradingscale2.entities.settings.ShownDecimals

internal class SetShownDecimalsUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
) : SetShownDecimalsUseCase {
    override suspend fun invoke(option: ShownDecimals): Option<Unit> = preferencesRepository.setShownDecimals(option)
}
