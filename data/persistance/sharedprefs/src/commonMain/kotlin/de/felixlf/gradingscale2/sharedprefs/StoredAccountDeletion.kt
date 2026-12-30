package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.sharing.ShareId
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.serialization.Serializable

/**
 * [stage] is text so that a name unknown to this version cannot make the whole preferences file unreadable. A record without
 * [keepsShares] and [sharesToStop] is from before #138: stop sharing, with nothing shown yet.
 */
@Serializable
data class StoredAccountDeletion(
    val uid: String,
    val removesLocalData: Boolean,
    val stage: String,
    val keepsShares: Boolean = false,
    val sharesToStop: List<String> = emptyList(),
    /** Missing in a record from before #121: there it was never so. */
    val isDeletedElsewhere: Boolean = false,
) {
    fun toPendingDeletion(): PendingAccountDeletion = PendingAccountDeletion(
        uid = uid,
        removesLocalData = removesLocalData,
        stage = AccountDeletionStage.entries.firstOrNull { it.name == stage } ?: AccountDeletionStage.Online,
        shares = if (keepsShares) SharesChoice.Keep else SharesChoice.Stop(shownShares()),
        isDeletedElsewhere = isDeletedElsewhere,
    )

    private fun shownShares() = sharesToStop.mapNotNull(ShareId::parseOrNull).toImmutableSet()
}
