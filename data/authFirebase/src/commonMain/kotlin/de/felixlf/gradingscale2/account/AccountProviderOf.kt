package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.SignInMethod

/** Google wins over a password: its address is confirmed by Google, and the expired form must offer it. */
internal fun accountProviderOf(providerIds: List<String>): AccountProvider = when {
    "google.com" in providerIds -> AccountProvider.Google
    "apple.com" in providerIds -> AccountProvider.Apple
    else -> AccountProvider.Password
}

/** Firebase's name for a way to sign in. */
internal val AccountProvider.providerId: String
    get() = when (this) {
        AccountProvider.Password -> "password"
        AccountProvider.Google -> "google.com"
        AccountProvider.Apple -> "apple.com"
    }

/** Null for a way this app does not know, which it then neither shows nor removes. */
internal fun signInMethodOf(providerId: String, email: String?): SignInMethod? =
    AccountProvider.entries.firstOrNull { it.providerId == providerId }?.let { SignInMethod(it, email) }
