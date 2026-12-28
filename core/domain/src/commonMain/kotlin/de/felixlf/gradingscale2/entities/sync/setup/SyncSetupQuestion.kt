package de.felixlf.gradingscale2.entities.sync.setup

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice

/**
 * What only the teacher can decide. The uids tie an answer to what was shown: after another sign-in or another owner it is
 * refused.
 */
sealed interface SyncSetupQuestion {
    /**
     * Both sides hold work of a teacher. [lastDevice] is the one seen last, null if the account has no entry of a device; show
     * only [lastChange] (server time) then.
     */
    data class BothHaveData(
        val accountUid: String,
        val here: DataCounts,
        val inAccount: DataCounts,
        val lastDevice: AccountDevice?,
        val lastChange: Long?,
    ) : SyncSetupQuestion

    /**
     * The data is another account's. The default is to go back. [unsentChanges] exist only here. The addresses are null if the
     * account has none.
     */
    data class DataOfOtherAccount(
        val ownerUid: String,
        val accountUid: String,
        val ownerEmail: String?,
        val signedInEmail: String?,
        val unsentChanges: Int,
    ) : SyncSetupQuestion {
        /** Without the addresses, which must not get into a log. */
        override fun toString(): String =
            "DataOfOtherAccount(ownerUid=$ownerUid, accountUid=$accountUid, unsentChanges=$unsentChanges)"
    }
}
