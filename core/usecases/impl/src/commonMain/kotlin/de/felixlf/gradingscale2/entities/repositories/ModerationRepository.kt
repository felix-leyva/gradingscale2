package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal interface ModerationRepository {
    val hidden: Flow<ImmutableList<HiddenShare>>
    val blocked: Flow<ImmutableList<BlockedSharer>>

    suspend fun hide(share: HiddenShare): Option<Unit>

    suspend fun show(id: ShareId): Option<Unit>

    suspend fun block(sharer: BlockedSharer): Option<Unit>

    suspend fun unblock(code: SharerCode): Option<Unit>
}
