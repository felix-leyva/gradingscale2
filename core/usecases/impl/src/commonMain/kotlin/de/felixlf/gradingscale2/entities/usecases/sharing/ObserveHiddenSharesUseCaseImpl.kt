package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.repositories.ModerationRepository
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal class ObserveHiddenSharesUseCaseImpl(private val moderationRepository: ModerationRepository) : ObserveHiddenSharesUseCase {
    override fun invoke(): Flow<ImmutableList<HiddenShare>> = moderationRepository.hidden
}
