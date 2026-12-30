package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What this device leaves out of the shared items (#298), newest first. */
internal data class ModerationLists(
    val hidden: ImmutableList<HiddenShare> = persistentListOf(),
    val blocked: ImmutableList<BlockedSharer> = persistentListOf(),
    /** The last "Show" or "Unblock" could not be stored. */
    val hasFailed: Boolean = false,
) {
    private val hiddenIds = hidden.map { it.id }.toSet()
    private val blockedCodes = blocked.map { it.code }.toSet()

    val size: Int get() = hidden.size + blocked.size

    fun hides(id: ShareId, by: SharerCode): Boolean = id in hiddenIds || by in blockedCodes
}
