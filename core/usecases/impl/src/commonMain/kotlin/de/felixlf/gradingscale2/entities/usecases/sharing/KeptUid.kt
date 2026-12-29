package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession

/** The signed-in account that may receive something: a mistyped address, not confirmed yet, must not. */
internal val AccountSession.keptUid: String?
    get() = (this as? AccountSession.SignedIn)?.account
        ?.takeUnless { it.provider == AccountProvider.Password && !it.isEmailConfirmed }
        ?.uid
