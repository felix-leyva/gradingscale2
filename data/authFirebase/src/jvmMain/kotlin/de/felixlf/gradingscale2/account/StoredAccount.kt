package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import kotlinx.serialization.Serializable

/**
 * What `account.bin` holds; never the password or an ID token. A null [refreshToken] means the sign-in expired.
 * Not a data class, so the token stays out of toString().
 */
@Serializable
internal class StoredAccount(
    val uid: String,
    val email: String?,
    val provider: AccountProvider,
    val isEmailConfirmed: Boolean,
    val refreshToken: String?,
) {
    fun toAccount(): Account = Account(uid, email, provider, isEmailConfirmed)

    fun withRefreshToken(token: String?): StoredAccount = StoredAccount(uid, email, provider, isEmailConfirmed, token)

    fun withProvider(provider: AccountProvider): StoredAccount =
        StoredAccount(uid, email, provider, isEmailConfirmed, refreshToken)

    fun withConfirmation(email: String?, isEmailConfirmed: Boolean): StoredAccount =
        StoredAccount(uid, email, provider, isEmailConfirmed, refreshToken)
}
