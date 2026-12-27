package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import kotlinx.serialization.Serializable

/** [provider] is text so that a name unknown to this version cannot make the whole preferences file unreadable. */
@Serializable
data class StoredSignedInAccount(
    val uid: String,
    val email: String?,
    val provider: String,
    val isEmailConfirmed: Boolean,
) {
    fun toAccount(): Account = Account(
        uid = uid,
        email = email,
        provider = AccountProvider.entries.firstOrNull { it.name == provider } ?: AccountProvider.Password,
        isEmailConfirmed = isEmailConfirmed,
    )
}
