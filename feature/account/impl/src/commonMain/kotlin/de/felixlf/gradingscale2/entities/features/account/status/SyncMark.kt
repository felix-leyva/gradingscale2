package de.felixlf.gradingscale2.entities.features.account.status

/**
 * What the row in the settings says about sync, and the mark on the gear of what waits for the teacher, while somebody is
 * signed in. One at a time: the order is that of [syncMarkOf].
 */
internal enum class SyncMark {
    UpdateNeeded,
    EmailNotConfirmed,
    ToLookAt,
    Offline,
    Paused,
    Syncing,
    Synced,

    /** Sync is off, or nothing is known that could be said truthfully. */
    None,
}
