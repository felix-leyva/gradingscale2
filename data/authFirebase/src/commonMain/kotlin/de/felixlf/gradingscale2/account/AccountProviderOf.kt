package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountProvider

/** Google wins over a password: its address is confirmed by Google, and the expired form must offer it. */
internal fun accountProviderOf(providerIds: List<String>): AccountProvider = when {
    "google.com" in providerIds -> AccountProvider.Google
    "apple.com" in providerIds -> AccountProvider.Apple
    else -> AccountProvider.Password
}
