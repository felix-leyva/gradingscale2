package de.felixlf.gradingscale2.entities.features.account.signin

/** What is known about how the existing account signs in. The server does not tell it, so it follows from what failed. */
internal enum class ExistingWay {
    /** An account with this address refused a new one: it may be either. */
    GoogleOrPassword,

    /** Google was refused for the address. */
    Password,
}
