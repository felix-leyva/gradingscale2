package de.felixlf.gradingscale2.entities.features.shared

import arrow.core.Option
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_undo_failed
import de.felixlf.gradingscale2.core.ui.resources.moderation_blocked_snackbar
import de.felixlf.gradingscale2.core.ui.resources.moderation_blocked_unnamed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.moderation_hidden_snackbar
import de.felixlf.gradingscale2.core.ui.resources.moderation_not_saved
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.BlockSharerUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HideShareUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ObserveBlockedSharersUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ObserveHiddenSharesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ShowShareUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.UnblockSharerUseCase
import de.felixlf.gradingscale2.uicomponents.uitext.uiTextOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/** Hides items and blocks people on this device, with "Undo", and takes both back (#298). Nothing is sent. */
internal class SharedModeration(
    observeHidden: ObserveHiddenSharesUseCase,
    observeBlocked: ObserveBlockedSharersUseCase,
    private val hideShare: HideShareUseCase,
    private val showShare: ShowShareUseCase,
    private val blockSharer: BlockSharerUseCase,
    private val unblockSharer: UnblockSharerUseCase,
    private val showSnackbar: ShowTextSnackbarUseCase,
) {
    private val hasFailed = MutableStateFlow(false)

    /** Nothing before both are read, so that no list shows what was hidden, not even for a moment. */
    val lists: Flow<ModerationLists> = combine(observeHidden(), observeBlocked(), hasFailed, ::ModerationLists)

    /** Whether the item is hidden now. */
    suspend fun hide(shown: SharedPreviewState.Shown): Boolean =
        hideShare(shown.id, shown.preview.type, shown.preview.name)
            .announce(uiTextOf(Res.string.moderation_hidden_snackbar, shown.preview.name)) { showShare(shown.id) }

    /** Whether the one who shared the item is blocked now. */
    suspend fun block(shown: SharedPreviewState.Shown): Boolean {
        val message = shown.preview.sharedBy
            ?.let { uiTextOf(Res.string.moderation_blocked_snackbar, it) }
            ?: uiTextOf(Res.string.moderation_blocked_unnamed_snackbar)
        return blockSharer(shown.by, shown.preview.sharedBy, shown.preview.name).announce(message) { unblockSharer(shown.by) }
    }

    suspend fun show(id: ShareId) = keepFailureOf(showShare(id))

    suspend fun unblock(code: SharerCode) = keepFailureOf(unblockSharer(code))

    /** An old failure says nothing about a list which is opened again. */
    fun forgetFailure() {
        hasFailed.value = false
    }

    private fun keepFailureOf(result: Option<Unit>) {
        hasFailed.value = result.isNone()
    }

    private fun Option<Unit>.announce(message: UiText, undo: suspend () -> Option<Unit>): Boolean {
        if (isNone()) {
            showSnackbar(uiTextOf(Res.string.moderation_not_saved), null)
        } else {
            showSnackbar(message) { undo().onNone { showSnackbar(uiTextOf(Res.string.classes_undo_failed), null) } }
        }
        return isSome()
    }
}
