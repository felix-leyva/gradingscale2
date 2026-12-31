package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage

internal class SetChosenGradePercentageUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
) : SetChosenGradePercentageUseCase {
    override suspend fun invoke(option: ChosenGradePercentage): Option<Unit> = preferencesRepository.setChosenGradePercentage(option)
}
