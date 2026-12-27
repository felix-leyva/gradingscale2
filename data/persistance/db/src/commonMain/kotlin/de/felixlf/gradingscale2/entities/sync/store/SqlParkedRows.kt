package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import arrow.core.raise.catch
import de.felixlf.gradingscale2.SyncStoreQueries
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

internal class SqlParkedRows(private val queries: SyncStoreQueries) : ParkedRows {
    override suspend fun heldKeys(): ImmutableSet<String> = queries.selectHeldKeys().awaitAsList().toImmutableSet()

    override suspend fun heldTombstoneKeys(): ImmutableSet<String> =
        queries.selectHeldRows().awaitAsList().filter { isTombstone(it.body) }.map { it.row_key }.toImmutableSet()

    /** Looks at the field alone, as the server rules do: the rest of a parked row may be unreadable. */
    private fun isTombstone(serverRow: String): Boolean {
        val row = catch({ Json.parseToJsonElement(serverRow) }) { _: SerializationException -> JsonNull }
        val deletedAt = (row as? JsonObject)?.get("deletedAt")
        return deletedAt != null && deletedAt !is JsonNull
    }
}
