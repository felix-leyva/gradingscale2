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
     * otherwise look up to date. Also ends a [Resync].
     */
    suspend fun setEpoch(epoch: Long)

    suspend fun setCursor(updatedAt: Long)

    /**
     * From now on the data belongs to [owner]: sequence, cursor and epoch from the start, capture on. Fails the transaction if
     * there is an owner: [LocalData.forgetAccount] goes first, or revs of one account would describe the rows of another.
     */
    suspend fun adopt(owner: NewOwner)

    /**
     * The data is an old copy (#117): a new device from here on, which downloads everything. The last known epoch stays in
     * [SyncState.resync]. Fails the transaction without an owner, and beside a batch in flight: [LocalChanges.setAsOldCopy] goes
     * first, or the batch would be sent under the new id. [deviceId] is one never used before, as in [NewOwner].
     */
    suspend fun beginOldCopy(deviceId: String, installationId: String)

    /**
     * The account was restored: [epoch] is the server's, and everything is downloaded again (#117). [KnownRows.forgetRevisions]
     * belongs in the same transaction. Fails it without an owner, and beside a batch in flight, whose end has to be known first.
     */
    suspend fun beginOtherEpoch(epoch: Long)

    /**
     * Ends a [Resync] of an account and a device without any epoch: there is nothing to download, so nothing else would ever end
     * it. Fails the transaction without such a resync, also if an epoch is known: only a complete download may end that one.
     */
    suspend fun endResync()

    /** The first complete sync of this owner has ended. Fails the transaction without an owner. */
    suspend fun setFirstSyncDone()
}
