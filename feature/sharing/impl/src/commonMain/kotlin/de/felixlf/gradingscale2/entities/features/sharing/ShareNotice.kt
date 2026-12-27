package de.felixlf.gradingscale2.entities.features.sharing

/** What the teacher should know about who is sharing, before they share. */
internal enum class ShareNotice {
    None,
    SignedOut,
    Unconfirmed,
    SignInExpired,
}
