package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val RUBRIC_FIELD = "p1"
private const val CLASS_FIELD = "p2"

/**
 * The classes of living evaluations that wait in `sync_parked`: SQLite refused one, or the return of its class, or its rubric
 * is late, or this app cannot read it. Such a class stays or comes back with a later pull. Its members must not go before that,
 * because later nobody knows them any more: a roster names only a part of them. An evaluation whose rubric is dead goes itself
 * and wants nothing.
 */
internal suspend fun SyncTransaction.wantedClasses(): Set<RowKey> {
    val living = parkedRows.all().map { RemoteRow.of(it) }.filter { it.isAlive }
    val livingKeys = living.mapNotNull { it.key }.toSet()
    return living
        .filter { it.key?.collection == SyncCollectionType.Evaluations }
        .filterNot { evaluation -> evaluation.parentIn(RUBRIC_FIELD)?.let { it !in livingKeys && isDeadHere(it) } ?: false }
        .mapNotNull { it.parentIn(CLASS_FIELD) }
        .toSet()
}

private suspend fun SyncTransaction.isDeadHere(key: RowKey): Boolean =
    knownRows.find(key)?.isDeleted == true && localRows.read(key) == LocalRow.Gone

/** From the fields that the server rules read, which every app version writes alike. */
private fun RemoteRow.parentIn(field: String): RowKey? =
    ((source as? JsonObject)?.get(field) as? JsonPrimitive)?.let { RowKeyCodec.decode(it.content).getOrNull() }
