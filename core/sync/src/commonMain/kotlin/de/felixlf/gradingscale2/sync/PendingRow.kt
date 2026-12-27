package de.felixlf.gradingscale2.sync

/** What a pending change means for the next batch. */
internal sealed interface PendingRow {
    /** Not data classes: the rows hold names. */
    class Upsert(val row: BatchRow) : PendingRow

    class Tombstone(val row: BatchRow) : PendingRow

    /** Its parent, its criterion or the server's version of the row itself has to be settled first. It stays pending. */
    data object Waits : PendingRow

    /** Nothing to send, or it can never be sent: it has left the pending ones. */
    data object Ended : PendingRow
}
