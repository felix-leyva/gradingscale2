package de.felixlf.gradingscale2.entities.daos

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import arrow.core.Option
import de.felixlf.gradingscale2.Blocked_sharer
import de.felixlf.gradingscale2.Hidden_share
import de.felixlf.gradingscale2.ModerationQueries
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class ModerationDaoImpl(
    private val queries: ModerationQueries,
    private val dispatcherProvider: DispatcherProvider,
) : ModerationDao {
    override fun observeHidden(): Flow<ImmutableList<HiddenShare>> =
        queries.selectHiddenShares()
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map { rows -> rows.mapNotNull(::hiddenShare).toImmutableList() }
            .distinctUntilChanged()

    override fun observeBlocked(): Flow<ImmutableList<BlockedSharer>> =
        queries.selectBlockedSharers()
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map { rows -> rows.mapNotNull(::blockedSharer).toImmutableList() }
            .distinctUntilChanged()

    override suspend fun hide(share: HiddenShare): Option<Unit> = write {
        queries.upsertHiddenShare(share.id.value, share.type.wireName, share.name, share.hiddenAt)
    }

    override suspend fun show(id: ShareId): Option<Unit> = write { queries.deleteHiddenShare(id.value) }

    override suspend fun block(sharer: BlockedSharer): Option<Unit> = write {
        queries.upsertBlockedSharer(sharer.code.value, sharer.sharedBy, sharer.fromItem, sharer.blockedAt)
    }

    override suspend fun unblock(code: SharerCode): Option<Unit> = write { queries.deleteBlockedSharer(code.value) }

    private suspend fun write(statement: suspend () -> Unit): Option<Unit> =
        withContext(dispatcherProvider.io) { Option.catch { statement() } }

    /** A row this version cannot read is left out, so that it does not take the others with it. */
    private fun hiddenShare(row: Hidden_share): HiddenShare? {
        val id = ShareId.parseOrNull(row.share_id) ?: return null
        val type = SharedType.entries.firstOrNull { it.wireName == row.type } ?: return null
        return HiddenShare(id, type, row.name, row.hidden_at)
    }

    private fun blockedSharer(row: Blocked_sharer): BlockedSharer? =
        SharerCode.parseOrNull(row.sharer_code)?.let { BlockedSharer(it, row.shared_by, row.from_item, row.blocked_at) }
}
