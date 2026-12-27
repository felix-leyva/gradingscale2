package de.felixlf.gradingscale2.sync

/** The answer of [KnownRevisionRule]. */
internal enum class RevisionCheck {
    /** Not taken over yet: the merge table decides. */
    DUE,

    /** Taken over already. What `sync_parked` has for the row stays. */
    KNOWN,

    /** A parked tombstone that this device has applied before. Only its entry goes: the row may have been made again since. */
    DELETED_BEFORE,

    /** Older than what this device knows, so its entry in `sync_parked` is out of date. */
    OUTDATED,
}
