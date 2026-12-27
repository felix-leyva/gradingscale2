package de.felixlf.gradingscale2.entities.sync.store

import arrow.core.Option

/** What the engine may use inside one [SyncStore.transaction]. Do not keep it: outside, each call would stand alone. */
interface SyncTransaction {
    val localRows: LocalRows
    val rowWriter: LocalRowWriter
    val changes: LocalChanges
    val knownRows: KnownRows
    val outbox: Outbox
    val parkedRows: ParkedRows
    val setAsideGrades: SetAsideGrades
    val notices: NoticeBook
    val devices: KnownDevices
    val relations: StoredRelations
    val state: SyncStateRecord
    val localData: LocalData

    /**
     * All of [block] or nothing of it, with a real `SAVEPOINT`; `None` means undone, and the transaction goes on. For
     * everything that belongs to one server row: content, [knownRows], entries.
     *
     * Do not nest it. Nothing in it may open a SQLDelight transaction, as every DAO write does: if that one fails, the outer
     * one is rolled back at its end. A cancellation passes, and what "fails the transaction" does so in here too.
     */
    suspend fun <T> savepoint(block: suspend SyncTransaction.() -> T): Option<T>
}
