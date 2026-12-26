package de.felixlf.gradingscale2.entities.features.account.signin

/** What the app may claim about the confirmation mail. */
internal enum class ConfirmationMail {
    Sent,
    NotSent,

    /** The account was already waiting when the window opened: nobody knows whether a mail ever arrived. */
    Earlier,
}
