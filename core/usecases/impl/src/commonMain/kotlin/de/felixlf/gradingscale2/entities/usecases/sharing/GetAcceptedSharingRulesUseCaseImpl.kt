package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import kotlinx.coroutines.flow.Flow

internal class GetAcceptedSharingRulesUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
) : GetAcceptedSharingRulesUseCase {
    override fun invoke(): Flow<Int?> = preferencesRepository.getAcceptedSharingRules()
}
