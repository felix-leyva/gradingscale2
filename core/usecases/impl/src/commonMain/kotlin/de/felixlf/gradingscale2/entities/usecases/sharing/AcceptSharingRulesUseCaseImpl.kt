package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import de.felixlf.gradingscale2.entities.sharing.SharingRules

internal class AcceptSharingRulesUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
) : AcceptSharingRulesUseCase {
    override suspend fun invoke(): Option<Unit> = preferencesRepository.setAcceptedSharingRules(SharingRules.VERSION)
}
