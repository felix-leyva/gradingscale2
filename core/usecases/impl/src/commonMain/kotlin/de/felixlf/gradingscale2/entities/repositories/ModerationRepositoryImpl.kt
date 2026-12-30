package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.ModerationDao
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal class ModerationRepositoryImpl(private val moderationDao: ModerationDao) : ModerationRepository {
    override val hidden: Flow<ImmutableList<HiddenShare>> =
        moderationDao.observeHidden().retryTransientErrors("hidden shares")

    override val blocked: Flow<ImmutableList<BlockedSharer>> =
        moderationDao.observeBlocked().retryTransientErrors("blocked sharers")

    override suspend fun hide(share: HiddenShare): Option<Unit> = moderationDao.hide(share)

    override suspend fun show(id: ShareId): Option<Unit> = moderationDao.show(id)

    override suspend fun block(sharer: BlockedSharer): Option<Unit> = moderationDao.block(sharer)

    override suspend fun unblock(code: SharerCode): Option<Unit> = moderationDao.unblock(code)
}
