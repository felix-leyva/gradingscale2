package de.felixlf.gradingscale2.entities.features.account.methods

import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError

internal sealed interface SignInMethodsError {
    data object MissingPassword : SignInMethodsError

    /** Only for a new password. */
    data object ShortPassword : SignInMethodsError

    data class Change(val error: ChangeSignInError) : SignInMethodsError

    data class Confirm(val error: ConfirmSignInError) : SignInMethodsError
}
