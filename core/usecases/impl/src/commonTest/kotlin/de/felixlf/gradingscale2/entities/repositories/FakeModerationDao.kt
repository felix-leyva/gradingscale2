package de.felixlf.gradingscale2.entities.repositories

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.ModerationDao
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeModerationDao : ModerationDao {
    private val hidden = MutableStateFlow<ImmutableList<HiddenShare>>(persistentListOf())
    private val blocked = MutableStateFlow<ImmutableList<BlockedSharer>>(persistentListOf())
    var fails = false

    override fun observeHidden(): Flow<ImmutableList<HiddenShare>> = hidden

    override fun observeBlocked(): Flow<ImmutableList<BlockedSharer>> = blocked

    override suspend fun hide(share: HiddenShare): Option<Unit> = write {
        hidden.value = (listOf(share) + hidden.value.filter { it.id != share.id }).toImmutableList()
    }

    override suspend fun show(id: ShareId): Option<Unit> = write {
        hidden.value = hidden.value.filter { it.id != id }.toImmutableList()
    }

    override suspend fun block(sharer: BlockedSharer): Option<Unit> = write {
        blocked.value = (listOf(sharer) + blocked.value.filter { it.code != sharer.code }).toImmutableList()
    }

    override suspend fun unblock(code: SharerCode): Option<Unit> = write {
        blocked.value = blocked.value.filter { it.code != code }.toImmutableList()
    }

    private fun write(change: () -> Unit): Option<Unit> {
        if (fails) return None
        change()
        return Some(Unit)
    }
}
