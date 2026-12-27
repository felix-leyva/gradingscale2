package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import kotlinx.serialization.Serializable

/** [stage] is text so that a name unknown to this version cannot make the whole preferences file unreadable. */
@Serializable
data class StoredAccountDeletion(
    val uid: String,
    val removesLocalData: Boolean,
    val stage: String,
) {
    fun toPendingDeletion(): PendingAccountDeletion = PendingAccountDeletion(
        uid = uid,
        removesLocalData = removesLocalData,
        stage = AccountDeletionStage.entries.firstOrNull { it.name == stage } ?: AccountDeletionStage.Online,
    )
}
