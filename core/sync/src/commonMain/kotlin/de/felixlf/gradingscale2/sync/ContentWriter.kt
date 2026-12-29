package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRowWriter
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The one place where a pull writes an upserted row, for line 1 and for a merged rubric of line 3. A rubric takes along the
 * grades on criteria it no longer has. So it waits for the last page if there are any: only then this device knows which of
 * them the other one deleted itself, and that no later page brings the criterion back.
 */
internal class ContentWriter(
    private val transaction: SyncTransaction,
    private val lostGrades: LostGrades,
    private val arrivals: RubricArrivalWatch,
    private val isLastPage: Boolean,
) {
    private val lostLevels = LostLevels(transaction)

    /** Left: nothing was written and the row waits. [deviceId] wrote the server's version, for notices and arrivals. */
    suspend fun write(item: SyncItem, deviceId: String): Either<ParkReason, Unit> = either {
        val levelKeys = (item as? SyncItem.Rubric)?.let { lostLevels.keysOf(it.key) }
        if (item is SyncItem.Rubric) {
            val lost = transaction.rowWriter.gradesLostBy(item)
            ensure(isLastPage || lost.isEmpty()) { ParkReason.IN_USE }
            lostGrades.settle(item.key, lost, deviceId)
            arrivals.beforeWrite(item.key, deviceId)
        }
        ensure(transaction.rowWriter.write(item)) { reasonWithoutPlace() }
        if (item is SyncItem.Rubric) lostLevels.tellRemoved(levelKeys, item, deviceId)
    }

    /** What [LocalRowWriter.write] finds no place for misses its criterion, which may come with a rubric that waits. */
    private fun reasonWithoutPlace(): ParkReason = if (isLastPage) ParkReason.MISSING_PARENT else ParkReason.IN_USE
}
