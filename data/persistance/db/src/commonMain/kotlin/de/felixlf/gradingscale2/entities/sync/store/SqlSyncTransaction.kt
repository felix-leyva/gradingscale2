package de.felixlf.gradingscale2.entities.sync.store

import arrow.core.Option

/** Holds no state of its own: which transaction is open is a matter of the driver. */
internal class SqlSyncTransaction(
    override val localRows: LocalRows,
    override val rowWriter: LocalRowWriter,
    override val changes: LocalChanges,
    override val knownRows: KnownRows,
    override val outbox: Outbox,
    override val parkedRows: ParkedRows,
    override val setAsideGrades: SetAsideGrades,
    override val notices: NoticeBook,
    override val devices: KnownDevices,
    override val relations: StoredRelations,
    override val state: SyncStateRecord,
    override val localData: LocalData,
    private val savepoint: SqlSavepoint,
) : SyncTransaction {
    override suspend fun <T> savepoint(block: suspend SyncTransaction.() -> T): Option<T> = savepoint.run { block() }
}
