package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import kotlinx.collections.immutable.ImmutableList

/**
 * `syncable` without the frozen entries. Unsent is `PENDING` or `FAILED`; a row has at most one of them. An `OLD_COPY` entry is not
 * unsent, and can stand beside one: that is an edit made after the copy was found.
 */
interface LocalChanges {
    /**
     * Records a change that no trigger saw: a tombstone for a child that only the server has, a class that comes back
     * (§7.2). Through `sync_mark`, so it coalesces like a trigger. Fails the transaction while capture is off, where the
     * view would ignore it silently: call it after `setCapture(true)`.
     */
    suspend fun mark(key: RowKey)

    /** Oldest first. */
    suspend fun pending(): ImmutableList<RowKey>

    suspend fun unsent(key: RowKey): SyncableStatus?

    /** Forgets the unsent change, if there is one: the row has nothing to send. */
    suspend fun drop(key: RowKey)

    /** The rows of [collection] that are `FAILED` with this code, oldest first; the engine may try them again (#110). */
    suspend fun failed(error: String, collection: SyncCollectionType): ImmutableList<RowKey>

    /** Whether any row is `FAILED`, whatever the code. */
    suspend fun hasFailed(): Boolean

    /**
     * Ends an unsent change, if there is one, as `FAILED` or `DISCARDED`; another [status] fails the transaction. [error]
     * is a code or a row key, never text of the row. It cannot tell whether the row was edited since the caller looked:
     * compare the row in the same transaction first.
     */
    suspend fun settle(key: RowKey, status: SyncableStatus, error: String?)

    /**
     * Every waiting, frozen and refused change becomes `OLD_COPY`, because nobody knows which of them the original device has
     * sent (#117). The batch in flight is dropped. One entry per row is left, with what was last sent of it and its
     * content of now.
     */
    suspend fun setAsOldCopy()

    /** Oldest first. */
    suspend fun ofOldCopy(): ImmutableList<OldCopyEntry>

    /** The `OLD_COPY` entry of the row [key], if it has one. */
    suspend fun oldCopy(key: RowKey): OldCopyEntry?

    /**
     * After a newer server version was taken over or merged, in the savepoint of that row: with [OldCopyEntry.base] used once
     * more, a value taken from the server would look like a change made here.
     */
    suspend fun dropOldCopy(key: RowKey)

    /**
     * The change counts from now on: back to `PENDING` without a trace of the old batch, or dropped if the row has an unsent
     * entry already. Does nothing without an `OLD_COPY` entry. Whether the row still differs from the server, and is not
     * parked, is for the caller to ask before.
     */
    suspend fun settleOldCopy(key: RowKey)
}
