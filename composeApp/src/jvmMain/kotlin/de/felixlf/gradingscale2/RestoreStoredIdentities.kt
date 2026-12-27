package de.felixlf.gradingscale2

import arrow.core.Either
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import io.github.aakira.napier.Napier

/**
 * The stored anonymous session is read when its token provider is created, and the account when its service is.
 * Both may wait for the OS keychain: doing it here keeps that wait off the Swing thread. Neither signs in. A build
 * without google-services.json starts anyway and never gets an anonymous token. The account is left alone while the
 * release switch is off.
 */
internal fun restoreStoredIdentities(features: AccountFeatures, session: () -> Unit, account: () -> Unit) {
    restoring("session", session)
    if (features.isEnabled) restoring("account", account)
}

private fun restoring(what: String, restore: () -> Unit) {
    Either.catch(restore).onLeft { Napier.w("Could not restore the $what: ${it::class.simpleName}") }
}
