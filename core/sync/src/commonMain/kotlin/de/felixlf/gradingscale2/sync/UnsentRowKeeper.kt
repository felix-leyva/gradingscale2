package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Line 3 of the merge table: an unsent change meets a newer server row. A rubric is merged with it, every other row keeps
 * the local content. Contents are compared by hash, because the order of descriptors has no meaning.
 */
internal class UnsentRowKeeper(
    private val transaction: SyncTransaction,
    private val writer: ContentWriter,
) {
    /**
     * Call it in the savepoint of the row, with capture off. [known] is from before this pull: it holds the base. Left:
     * nothing was written and the row waits.
     *
     * Throws if the merged rubric cannot be written. Only an exception undoes the savepoint; the row is then parked as
     * `REFUSED` with the old base, so that a later pull merges again. Keeping the local version instead would send it over
     * the other device's work, perhaps only because the disk was full.
     */
    suspend fun keep(
        known: KnownRow?,
        local: RowChange.Upsert,
        server: RemoteContent.Upsert,
        serverHash: String,
    ): Either<ParkReason, Unit> = either {
        // Not merged if equal: a merge could drop a text whose level is long gone, and send what both devices agree on.
        val result = if (local.hash == serverHash) local.item else merged(known, local.item, server.item)
        val resultHash = ContentHash.of(result)
        val isNewContent = resultHash != local.hash
        if (isNewContent) writer.write(result, server.by).bind()
        when {
            resultHash == serverHash -> transaction.changes.drop(result.key)
            // Makes a `FAILED` entry `PENDING`, because the content is new.
            isNewContent -> transaction.recorded { changes.mark(result.key) }
        }
    }

    private suspend fun merged(known: KnownRow?, local: SyncItem, server: SyncItem): SyncItem {
        if (local !is SyncItem.Rubric || server !is SyncItem.Rubric) return local
        val base = known?.base?.let { SyncBase.read(known.key, it).getOrNull() } as? SyncItem.Rubric
        return RubricRowMerge.merge(base, local, server, scalesOf(base, local, server))
    }

    private suspend fun scalesOf(base: SyncItem.Rubric?, local: SyncItem.Rubric, server: SyncItem.Rubric): ImmutableList<GradeScale> =
        RubricRowMerge.neededScaleIds(base, local, server)
            .mapNotNull { transaction.localRows.gradeScale(it).getOrNull() }
            .toImmutableList()
}
