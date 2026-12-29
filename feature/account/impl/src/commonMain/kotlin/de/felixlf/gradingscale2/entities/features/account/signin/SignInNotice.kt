package de.felixlf.gradingscale2.entities.features.account.signin

internal sealed interface SignInNotice {
    data object NotConfirmedYet : SignInNotice

    data object SentAgain : SignInNotice

    /** Google was asked for the account of [expected] and another one was chosen, so nothing was added to either. */
    data class OtherAccount(val expected: String) : SignInNotice
}
