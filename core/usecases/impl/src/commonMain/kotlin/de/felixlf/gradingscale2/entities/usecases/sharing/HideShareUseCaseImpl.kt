package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.ModerationRepository
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType

internal class HideShareUseCaseImpl(
    private val moderationRepository: ModerationRepository,
    private val clock: DeviceClock,
) : HideShareUseCase {
    override suspend fun invoke(id: ShareId, type: SharedType, name: String): Option<Unit> =
        moderationRepository.hide(HiddenShare(id, type, name, hiddenAt = clock()))
}
