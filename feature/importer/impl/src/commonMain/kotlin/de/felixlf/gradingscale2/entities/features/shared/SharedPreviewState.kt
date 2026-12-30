package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError

internal sealed interface SharedPreviewState {
    data object None : SharedPreviewState

    /** An item was tapped; [id] marks its row. */
    sealed interface Open : SharedPreviewState {
        val id: ShareId
    }

    data class Loading(override val id: ShareId) : Open

    data class Shown(
        override val id: ShareId,
        val preview: SharedPreview,
        /** Who shared it, to report or block. */
        val by: SharerCode,
        val showsDescriptors: Boolean = false,
        /** Null until the stored items are read: no button may show before. */
        val copy: SharedCopyState? = null,
    ) : Open

    data class Failed(override val id: ShareId, val error: SharingError) : Open
}
