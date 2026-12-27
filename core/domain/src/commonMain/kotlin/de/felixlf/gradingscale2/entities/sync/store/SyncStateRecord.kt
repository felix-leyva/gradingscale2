package de.felixlf.gradingscale2.entities.sync.store

/** The one row of `sync_state`. Every write fails the transaction unless exactly that row changed. */
interface SyncStateRecord {
    suspend fun read(): SyncState

    /** Whether local changes are recorded. To switch it off for some writes, set it back in the same transaction. */
    suspend fun setCapture(isOn: Boolean)

    suspend fun setNextSeq(seq: Long)

    /**
     * Means "this device has everything of [epoch]". Only two callers: a complete download (#111, #117), and the confirm
     * of the batch that created the epoch, before which the account had no rows. A device that skipped the download would
     * otherwise look up to date.
     */
    suspend fun setEpoch(epoch: Long)

    suspend fun setCursor(updatedAt: Long)
}
