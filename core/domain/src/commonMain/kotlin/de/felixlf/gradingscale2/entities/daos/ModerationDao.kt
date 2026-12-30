package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * What a teacher does not want to see of others (#298). It belongs to the device, not to an account: it is never sent, and
 * a removal of the local data leaves it. Both lists come newest first.
 */
interface ModerationDao {
    fun observeHidden(): Flow<ImmutableList<HiddenShare>>

    fun observeBlocked(): Flow<ImmutableList<BlockedSharer>>

    /** An item which is hidden already gets the new time. */
    suspend fun hide(share: HiddenShare): Option<Unit>

    /** Also a success if the item is not hidden. */
    suspend fun show(id: ShareId): Option<Unit>

    /** Someone who is blocked already gets the new name, item and time. */
    suspend fun block(sharer: BlockedSharer): Option<Unit>

    /** Also a success if nobody with this code is blocked. */
    suspend fun unblock(code: SharerCode): Option<Unit>
}
