package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider

/** Sync starts only for confirmed addresses (ux §8). Google and Apple addresses come confirmed by their provider. */
internal fun Account.needsConfirmation(): Boolean = provider == AccountProvider.Password && !isEmailConfirmed
