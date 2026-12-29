package de.felixlf.gradingscale2.entities.sync

/** Whether the server has the data of this device that counts as sent, from a fresh look and never from a status. */
enum class ServerCopy {
    /** The account is not marked for deletion and has the epoch that this device knows. */
    Present,

    /** The account is being deleted, or was. What is on this device may be all that is left. */
    AccountDeleted,

    /** No mark of a deletion, but the data in the account is gone or is not the one this device knows. */
    Missing,

    /** Offline, no valid sign-in, no answer in time, or a first sync that has not ended. */
    Unknown,
}
