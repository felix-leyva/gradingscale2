package de.felixlf.gradingscale2.entities.sync.store

/** What the engine may use inside one [SyncStore.transaction]. Do not keep it: outside, each call would stand alone. */
interface SyncTransaction {
    val localRows: LocalRows
    val changes: LocalChanges
    val knownRows: KnownRows
    val outbox: Outbox
    val parkedRows: ParkedRows
    val state: SyncStateRecord
}
