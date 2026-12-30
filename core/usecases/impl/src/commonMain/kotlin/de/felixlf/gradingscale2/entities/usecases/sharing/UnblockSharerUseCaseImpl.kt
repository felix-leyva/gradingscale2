package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.ModerationRepository
import de.felixlf.gradingscale2.entities.sharing.SharerCode

internal class UnblockSharerUseCaseImpl(private val moderationRepository: ModerationRepository) : UnblockSharerUseCase {
    override suspend fun invoke(code: SharerCode): Option<Unit> = moderationRepository.unblock(code)
}
