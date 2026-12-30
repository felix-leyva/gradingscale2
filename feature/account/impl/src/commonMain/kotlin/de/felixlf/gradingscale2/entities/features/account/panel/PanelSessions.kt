package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountSession

internal val AccountSession.knownAccount: Account?
    get() = when (this) {
        is AccountSession.SignedIn -> account
        is AccountSession.SignInExpired -> account
        AccountSession.Restoring, AccountSession.SignedOut -> null
    }

internal val AccountSession.knownUid: String? get() = knownAccount?.uid

/** Null for a session without a panel. */
internal fun panelAccountOf(session: AccountSession): PanelAccount? = when (session) {
    is AccountSession.SignedIn -> panelAccount(session.account, isExpired = false, forgetsSignIn = !session.survivesRestart)
    is AccountSession.SignInExpired -> panelAccount(session.account, isExpired = true, forgetsSignIn = false)
    AccountSession.Restoring, AccountSession.SignedOut -> null
}

private fun panelAccount(account: Account?, isExpired: Boolean, forgetsSignIn: Boolean) = PanelAccount(
    initial = account?.email?.trim()?.firstOrNull()?.uppercase(),
    email = account?.email?.takeIf(String::isNotBlank),
    provider = account?.provider,
    isExpired = isExpired,
    forgetsSignIn = forgetsSignIn,
)
