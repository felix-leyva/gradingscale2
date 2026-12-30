package de.felixlf.gradingscale2.entities.models.account

import kotlinx.collections.immutable.persistentSetOf

/**
 * What this device still has to do for an account that is being deleted. A record from before #138 has no [shares]. Nothing was
 * shown then, so while the online part is open, items are asked about. At [AccountDeletionStage.Account] or
 * [AccountDeletionStage.AccountRequested] that part is over: items of such a record stay online, and no box is shown.
 */
data class PendingAccountDeletion(
    val uid: String,
    val removesLocalData: Boolean,
    val stage: AccountDeletionStage,
    val shares: SharesChoice = SharesChoice.Stop(persistentSetOf()),
    /**
     * The account was deleted somewhere else, and the teacher has not chosen yet what happens to the data here: start-up must
     * ask, not end the record as "keep". It is about the sign-in from before it was stored; a later one proves it wrong.
     */
    val isDeletedElsewhere: Boolean = false,
)
