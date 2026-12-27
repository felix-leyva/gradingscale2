package de.felixlf.gradingscale2.entities.features.account.delete

/** The session of an account that is not the deleted one. No text may then say "your account was deleted". */
internal enum class OtherSession {
    SignedIn,

    /** This account cannot be deleted before a new sign-in. */
    Expired,
}
