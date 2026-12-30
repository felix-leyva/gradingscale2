package de.felixlf.gradingscale2.entities.sync

/**
 * Life of one local change on its way to the server (sync/sync-engine-architecture.md §4 in gradingscale2design).
 * The names are stored in the database and used by its SQL: never rename one.
 */
enum class SyncableStatus {
    /** Changed locally, not sent. Holds no content: the row is read when a batch is built. */
    PENDING,

    /** Part of the batch in flight, whose content is frozen. A new edit of the row gets its own [PENDING] entry. */
    SENDING,

    /** The server accepted the batch, but its ack has not been read back yet. */
    SENT,

    /** Nobody knows whether the server committed: a timeout, a server error, or the app stopped while sending. */
    UNKNOWN,

    /** The ack names our batch, so the row arrived. */
    CONFIRMED,

    /** The server refuses this row for good; the user has to look at it. */
    FAILED,

    /** Lost against a delete on another device; kept until the user has seen the notice. */
    DISCARDED,

    /**
     * Unsent when the data turned out to be an old copy (#117). It counts for the teacher, but is not sent before a complete
     * download has shown whether the server has something newer.
     */
    OLD_COPY,
}
