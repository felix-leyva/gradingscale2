package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

internal fun TransportError.toAccountError(): AccountError = when (this) {
    TransportError.SignInNeeded -> AccountError.SessionExpired
    TransportError.OtherAccount -> AccountError.NotSignedIn
    TransportError.Unreachable -> AccountError.Offline
    TransportError.Refused -> AccountError.Unexpected("deletion-refused")
    TransportError.BadAnswer -> AccountError.Unexpected("deletion-bad-answer")
}
