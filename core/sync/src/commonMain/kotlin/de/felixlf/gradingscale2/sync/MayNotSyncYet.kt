package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider

/** Nothing may sync with an address nobody has confirmed. Other providers have confirmed it themselves. */
internal val Account.mayNotSyncYet: Boolean
    get() = provider == AccountProvider.Password && !isEmailConfirmed
