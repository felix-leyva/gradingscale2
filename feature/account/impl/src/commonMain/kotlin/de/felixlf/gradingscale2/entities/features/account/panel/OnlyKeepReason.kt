package de.felixlf.gradingscale2.entities.features.account.panel

internal enum class OnlyKeepReason {
    /** The online copy is gone or was replaced. */
    NotOnServer,

    /** Somebody has begun to delete the account; whether it is gone already is not known here. */
    AccountBeingDeleted,
}
