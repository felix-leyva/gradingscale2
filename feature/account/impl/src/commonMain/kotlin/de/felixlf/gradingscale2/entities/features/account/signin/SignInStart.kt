package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession

/** Where the window opens for a session. */
internal sealed interface SignInStart {
    data class Show(val step: SignInStep, val email: String = "") : SignInStart

    data object NothingToDo : SignInStart

    /** The session is not known yet. */
    data object Wait : SignInStart

    companion object {
        fun of(session: AccountSession): SignInStart = when (session) {
            AccountSession.Restoring -> Wait
            AccountSession.SignedOut -> Show(SignInStep.Providers)
            is AccountSession.SignInExpired -> expired(session.account)
            is AccountSession.SignedIn -> signedIn(session.account)
        }

        private fun expired(account: Account?): SignInStart =
            if (account?.provider == AccountProvider.Password) {
                Show(SignInStep.EmailSignIn, account.email.orEmpty())
            } else {
                Show(SignInStep.Providers)
            }

        private fun signedIn(account: Account): SignInStart =
            if (account.needsConfirmation()) {
                Show(SignInStep.CheckInbox(ConfirmationMail.Earlier), account.email.orEmpty())
            } else {
                NothingToDo
            }
    }
}
