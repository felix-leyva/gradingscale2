package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.ModerationRepository
import de.felixlf.gradingscale2.entities.sharing.ShareId

internal class ShowShareUseCaseImpl(private val moderationRepository: ModerationRepository) : ShowShareUseCase {
    override suspend fun invoke(id: ShareId): Option<Unit> = moderationRepository.show(id)
}
