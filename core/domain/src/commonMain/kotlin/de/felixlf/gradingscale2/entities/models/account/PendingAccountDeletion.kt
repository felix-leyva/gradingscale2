package de.felixlf.gradingscale2.entities.models.account

import kotlinx.collections.immutable.persistentSetOf

/**
 * What this device still has to do for an account that is being deleted. A record from before #138 has no [shares]: nothing was
 * shown then, so items are asked about, neither removed nor left silently.
 */
data class PendingAccountDeletion(
    val uid: String,
    val removesLocalData: Boolean,
    val stage: AccountDeletionStage,
    val shares: SharesChoice = SharesChoice.Stop(persistentSetOf()),
)
