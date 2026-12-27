package de.felixlf.gradingscale2.entities.sync.store

/** Holds no state of its own: which transaction is open is a matter of the driver. */
internal class SqlSyncTransaction(
    override val localRows: LocalRows,
    override val changes: LocalChanges,
    override val knownRows: KnownRows,
    override val outbox: Outbox,
    override val parkedRows: ParkedRows,
    override val state: SyncStateRecord,
) : SyncTransaction
