package de.felixlf.gradingscale2.entities.features.account.methods

/** What the screen is opened for. */
internal enum class SignInMethodsEntry {
    List,

    /** The teacher wanted email and password and has just signed in the old way. */
    AddPassword,

    /** The same for Google, which needs its own tap, or a browser blocks the pop-up. */
    AddGoogle,
}
