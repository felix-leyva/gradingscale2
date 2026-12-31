package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** The content of a rubric that another device deleted and that stays, because an evaluation here needs it. */
internal class RubricReturn(
    private val transaction: SyncTransaction,
    private val upserts: UpsertApplier,
) {
    /**
     * Call it in the savepoint of the [tombstone], before it is known. What it carries is the server's last living version, which
     * this device may never have pulled. So it is taken over like any other one: criteria that grades of other devices need are
     * there again, and an unsent edit is merged with it.
     *
     * Without content in the tombstone the rubric stays as it is here. Left: it is damaged, nobody knows what was in it, and the
     * tombstone waits.
     */
    suspend fun takeOverContent(row: DueRow, tombstone: RemoteContent.Tombstone): Either<ParkReason, Unit> = either {
        val isDamaged = transaction.localRows.read(tombstone.key) == LocalRow.Damaged
        val content = tombstone.keptItem ?: if (isDamaged) ensureNotNull(lastSynced(row)) { ParkReason.IN_USE } else return@either
        // The deleting device did not write this version, and nobody knows who did
        upserts.apply(row, RemoteContent.Upsert(content, tombstone.rev - 1, by = RemoteRow.NO_DEVICE)).bind()
    }

    private fun lastSynced(row: DueRow): SyncItem? =
        row.known?.let { known -> known.base?.let { SyncBase.read(known.key, it).getOrNull() } }
}
