package de.felixlf.gradingscale2.entities.sync

/** Why sync stands still until somebody does something. Local work goes on. */
enum class SyncPause {
    SIGN_IN_EXPIRED,
    OTHER_ACCOUNT,
    EMAIL_NOT_CONFIRMED,
    ACCOUNT_DELETED,

    /** The server takes no changes from anyone at the moment. */
    WRITING_PAUSED,
    APP_TOO_OLD,
}
