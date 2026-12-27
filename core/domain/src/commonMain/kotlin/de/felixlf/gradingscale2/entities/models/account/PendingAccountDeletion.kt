package de.felixlf.gradingscale2.entities.models.account

/** What this device still has to do for an account that is being deleted. */
data class PendingAccountDeletion(val uid: String, val removesLocalData: Boolean, val stage: AccountDeletionStage)
