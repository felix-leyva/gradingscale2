package de.felixlf.gradingscale2.entities.models.account

/** What shows that the teacher, and not just somebody who holds the device, asks for it. */
sealed interface SignInProof {
    /** Not a data class: the password must not show up in toString(). */
    class Password(val value: String) : SignInProof

    data object Google : SignInProof
}
