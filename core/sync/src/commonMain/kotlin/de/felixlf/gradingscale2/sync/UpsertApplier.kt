package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** The lines 1, 3 and 5 of the merge table, for one page: it remembers which parents it found. */
internal class UpsertApplier(private val transaction: SyncTransaction, private val writer: ContentWriter) {
    /** So that 200 grades of one student do not read the same evaluation 200 times. No upsert deletes a parent. */
    private val storedParents = mutableSetOf<RowKey>()
    private val unsentRows = UnsentRowKeeper(transaction, writer)

    /**
     * Call it in a savepoint. Left: nothing was written and the row waits. The rule goes first: a row deleted here is not
     * parked for a missing parent, or its tombstone would never be sent. What is known afterwards is the server's row, never a
     * merged one: that is what both devices agree on until the push is confirmed.
     */
    suspend fun apply(row: DueRow, upsert: RemoteContent.Upsert): Either<ParkReason, Unit> = either {
        val item = upsert.item
        val local = LocalVersion.read(transaction, item.key, row.known)
        val hash = ContentHash.of(item)
        when (RemoteRowRule.decide(isTombstone = false, isUnsent = local.isUnsent, isStored = local.isStored)) {
            RemoteRowAction.WRITE -> write(item, local)
            RemoteRowAction.KEEP_LOCAL -> unsentRows.keep(row.known, local.change as RowChange.Upsert, item, hash).bind()
            else -> Unit
        }
        transaction.knownRows.put(KnownRow(item.key, upsert.rev, isDeleted = false, hash = hash, base = SyncBase.of(item)))
    }

    private suspend fun Raise<ParkReason>.write(item: SyncItem, local: LocalVersion) {
        ensure(item.parents.all { isStored(it) }) { ParkReason.MISSING_PARENT }
        writer.write(item).bind()
        if (local.hasEntry) transaction.changes.drop(item.key)
    }

    private suspend fun isStored(parent: RowKey): Boolean {
        if (parent !in storedParents && transaction.localRows.read(parent) != LocalRow.Gone) storedParents += parent
        return parent in storedParents
    }
}
