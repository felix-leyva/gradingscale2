package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.account.Account
import kotlinx.coroutines.flow.Flow

/**
 * Who this device signed in, kept outside the SDK: the SDKs answer a rejected sign-in by forgetting the user,
 * which alone looks like a sign-out. Desktop does not use it; its account file already says this.
 */
interface SignedInAccountDao {
    fun getSignedInAccount(): Flow<Account?>

    /** null clears. None = not stored. */
    suspend fun setSignedInAccount(account: Account?): Option<Unit>
}
