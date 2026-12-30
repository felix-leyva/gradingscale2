package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.ModerationRepository
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.SharerCode

internal class BlockSharerUseCaseImpl(
    private val moderationRepository: ModerationRepository,
    private val clock: DeviceClock,
) : BlockSharerUseCase {
    override suspend fun invoke(code: SharerCode, sharedBy: String?, fromItem: String): Option<Unit> =
        moderationRepository.block(BlockedSharer(code, sharedBy, fromItem, blockedAt = clock()))
}
