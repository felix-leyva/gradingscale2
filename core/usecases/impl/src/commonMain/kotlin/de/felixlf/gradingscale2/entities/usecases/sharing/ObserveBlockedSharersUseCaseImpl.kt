package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.repositories.ModerationRepository
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal class ObserveBlockedSharersUseCaseImpl(private val moderationRepository: ModerationRepository) : ObserveBlockedSharersUseCase {
    override fun invoke(): Flow<ImmutableList<BlockedSharer>> = moderationRepository.blocked
}
