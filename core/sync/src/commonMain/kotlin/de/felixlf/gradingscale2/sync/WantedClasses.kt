package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The classes of living evaluations that wait in `sync_parked`: SQLite refused one, or the return of its class, or its rubric
 * is late. Such a class stays or comes back with a later pull. Its members must not go before that, because later nobody knows
 * them any more: a roster names only a part of them. An evaluation whose rubric is dead goes itself and wants nothing.
 */
internal suspend fun SyncTransaction.wantedClasses(): Set<RowKey> {
    val living = parkedRows.all().map { RemoteRow.of(it) }.filter { it.isAlive }
    val livingKeys = living.mapNotNull { it.key }.toSet()
    return living
        .mapNotNull { (it.content as? RemoteContent.Upsert)?.item as? SyncItem.Evaluation }
        .filter { evaluation -> evaluation.parentIn(SyncCollectionType.Rubrics).let { it in livingKeys || !isDeadHere(it) } }
        .map { it.parentIn(SyncCollectionType.Classes) }
        .toSet()
}

private suspend fun SyncTransaction.isDeadHere(key: RowKey): Boolean =
    knownRows.find(key)?.isDeleted == true && localRows.read(key) == LocalRow.Gone

private fun SyncItem.Evaluation.parentIn(collection: SyncCollectionType): RowKey = parents.first { it.collection == collection }
