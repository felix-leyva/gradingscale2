package de.felixlf.gradingscale2.uicomponents.account

/** How the account button looks; core:ui knows no session types. */
enum class AccountIndicator {
    /** The session is not known yet: must not invite to sign in. */
    Unknown,
    SignedOut,
    SignedIn,
    Expired,

    /** A deletion of the account is not finished. */
    DeletionOpen,
}
