package de.felixlf.gradingscale2.uicomponents.account

/** How the account button looks; core:ui knows no session types. */
enum class AccountIndicator {
    /** The session is not known yet: must not invite to sign in. */
    Unknown,
    SignedOut,

    /** Signed in, and there is nothing to say about sync: this build or this device has none. */
    SignedIn,
    Synced,
    Syncing,
    Offline,

    /** Sync stands still and continues without the teacher. */
    Paused,

    /** Something sync changed by itself waits to be looked at. */
    ToLookAt,
    UpdateNeeded,
    EmailNotConfirmed,
    Expired,

    /** A deletion of the account is not finished. */
    DeletionOpen,
}
