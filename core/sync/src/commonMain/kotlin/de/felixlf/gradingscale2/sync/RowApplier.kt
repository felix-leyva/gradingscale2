package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** Takes over one server row in its own savepoint, so that one that fails is parked and the next one goes on. */
internal class RowApplier(
    private val transaction: SyncTransaction,
    private val parking: RowParking,
    private val upserts: UpsertApplier,
    private val tombstones: TombstoneApplier,
) {
    /** Parking stands outside of the savepoint, which undoes everything the refused row had written. */
    suspend fun apply(due: DueRow): RowResult = transaction.savepoint { takeOver(due) }
        .getOrElse { ParkReason.REFUSED.left() }
        .fold(ifLeft = { waits(due, it) }, ifRight = { takenOver(due) })

    private suspend fun takeOver(due: DueRow): Either<ParkReason, Unit> {
        val outcome = when (val content = due.row.content) {
            is RemoteContent.Upsert -> upserts.apply(due, content)
            is RemoteContent.Tombstone -> tombstones.apply(due, content)
            RemoteContent.Unreadable -> ParkReason.UNDECODABLE.left()
        }
        if (outcome.isRight() && due.entry != null) transaction.parkedRows.remove(due.entry.rowKey)
        return outcome
    }

    /**
     * A missing row that cannot be deleted stays, and [ResyncEnd] has it sent. `NEWER_SCHEMA` says more than `REFUSED`; that its
     * `rev` is not in `sync_row` tells that it was refused.
     */
    private suspend fun waits(due: DueRow, reason: ParkReason): RowResult = when {
        due.isMissing -> RowResult(RowParking.collectionOf(due.row), isNews = false, newlyParkedAs = null)
        reason == ParkReason.REFUSED && due.row.isNewerSchema -> parking.park(due, ParkReason.NEWER_SCHEMA)
        reason == ParkReason.IN_USE -> parking.park(due, earlierFault(due) ?: reason)
        else -> parking.park(due, reason)
    }

    /**
     * Why this version of the row failed in an earlier pull. It stays while the row waits for the last page, or the same fault
     * would be reported with every pull of several pages. An entry nobody could read then is no such reason: it is not tried
     * again, and now the row can be read.
     */
    private fun earlierFault(due: DueRow): ParkReason? =
        due.entry?.takeIf { it.rev == due.row.rev }?.reason?.takeIf { it != ParkReason.UNDECODABLE }

    /**
     * A row of a newer app is held, or the next local edit would remove the fields this app cannot see. A tombstone too: the
     * server refuses a row with a lower `s` than the one it has, and with it the whole batch.
     */
    private suspend fun takenOver(due: DueRow): RowResult =
        if (due.row.isNewerSchema) {
            parking.park(due, ParkReason.NEWER_SCHEMA).copy(isNews = true)
        } else {
            RowResult(RowParking.collectionOf(due.row), isNews = true, newlyParkedAs = null)
        }
}
