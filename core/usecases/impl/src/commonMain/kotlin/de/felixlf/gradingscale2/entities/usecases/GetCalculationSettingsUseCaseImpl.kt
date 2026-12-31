package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import kotlinx.coroutines.flow.Flow

internal class GetCalculationSettingsUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
) : GetCalculationSettingsUseCase {
    override fun invoke(): Flow<CalculationSettings> = preferencesRepository.getCalculationSettings()
}
