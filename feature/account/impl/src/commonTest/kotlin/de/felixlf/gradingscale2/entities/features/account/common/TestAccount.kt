package de.felixlf.gradingscale2.entities.features.account.common

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider

internal fun testAccount(
    email: String? = "teacher@example.com",
    provider: AccountProvider = AccountProvider.Password,
    isEmailConfirmed: Boolean = true,
) = Account(uid = "uid-1", email = email, provider = provider, isEmailConfirmed = isEmailConfirmed)
