package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val RUBRIC_FIELD = "p1"
private const val CLASS_FIELD = "p2"

/**
 * Rubric and class of every living evaluation in `sync_parked`, also deleted ones: they can come back. SQLite refused the
 * evaluation, or the return of a parent, or a parent is late, or this app cannot read it. So what such a parent still has here
 * must not go before that. For a class these are its members: later nobody knows them any more, because a roster names only a
 * part of them.
 */
internal suspend fun SyncTransaction.wantedParents(): Set<RowKey> = parkedRows.all()
    .map { RemoteRow.of(it) }
    .filter { it.isAlive && it.key?.collection == SyncCollectionType.Evaluations }
    .flatMap { listOfNotNull(it.parentIn(RUBRIC_FIELD), it.parentIn(CLASS_FIELD)) }
    .toSet()

/** From the fields that the server rules read, which every app version writes alike. */
private fun RemoteRow.parentIn(field: String): RowKey? =
    ((source as? JsonObject)?.get(field) as? JsonPrimitive)?.let { RowKeyCodec.decode(it.content).getOrNull() }
