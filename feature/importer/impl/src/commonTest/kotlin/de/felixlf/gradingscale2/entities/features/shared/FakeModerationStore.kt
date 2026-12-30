package de.felixlf.gradingscale2.entities.features.shared

import arrow.core.None
import arrow.core.Option
import arrow.core.some
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest

/** What the device keeps, behind the six use cases, and the snackbars with their "Undo". */
@OptIn(ExperimentalCoroutinesApi::class)
internal class FakeModerationStore {
    val hidden = MutableStateFlow<ImmutableList<HiddenShare>>(persistentListOf())
    val blocked = MutableStateFlow<ImmutableList<BlockedSharer>>(persistentListOf())
    val snackbars = mutableListOf<Pair<UiText, (suspend () -> Unit)?>>()
    var isBroken = false

    /** False until the lists are read. */
    val isRead = MutableStateFlow(true)

    val moderation = SharedModeration(
        observeHidden = { onceRead(hidden) },
        observeBlocked = { onceRead(blocked) },
        hideShare = ::hide,
        showShare = ::show,
        blockSharer = ::block,
        unblockSharer = ::unblock,
        showSnackbar = ShowTextSnackbarUseCase { message, onUndo -> snackbars += message to onUndo },
    )

    private fun <T> onceRead(lists: Flow<T>): Flow<T> = isRead.filter { it }.flatMapLatest { lists }

    fun hide(id: ShareId, type: SharedType, name: String): Option<Unit> =
        write { hidden.value = (listOf(HiddenShare(id, type, name, 1)) + hidden.value).toImmutableList() }

    fun show(id: ShareId): Option<Unit> = write { hidden.value = hidden.value.filterNot { it.id == id }.toImmutableList() }

    fun unblock(code: SharerCode): Option<Unit> =
        write { blocked.value = blocked.value.filterNot { it.code == code }.toImmutableList() }

    fun block(code: SharerCode, sharedBy: String?, fromItem: String): Option<Unit> =
        write { blocked.value = (listOf(BlockedSharer(code, sharedBy, fromItem, 1)) + blocked.value).toImmutableList() }

    private fun write(change: () -> Unit): Option<Unit> {
        if (isBroken) return None
        change()
        return Unit.some()
    }
}
