package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import arrow.core.raise.catch
import de.felixlf.gradingscale2.SyncApplyQueries
import de.felixlf.gradingscale2.SyncStoreQueries
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

internal class SqlParkedRows(
    private val queries: SyncStoreQueries,
    private val applyQueries: SyncApplyQueries,
) : ParkedRows {
    override suspend fun all(): ImmutableList<ParkedRow> =
        applyQueries.selectParkedServerRows(::toParkedRow).awaitAsList().toImmutableList()

    override suspend fun park(row: ParkedRow) {
        val stored = applyQueries.selectParkedRow(row.rowKey, ::toParkedRow).awaitAsOneOrNull()
        if (stored != null && isSame(stored, row)) return
        val rev = row.rev ?: NO_REV
        val updatedRows = applyQueries.updateParkedRow(rev, row.source, row.reason.name, row.appVersion, row.rowKey)
        if (updatedRows == 0L) applyQueries.insertParkedRow(row.rowKey, rev, row.source, row.reason.name, row.appVersion)
    }

    override suspend fun remove(rowKey: String) {
        applyQueries.deleteParkedRow(rowKey)
    }

    override suspend fun removeAll() {
        applyQueries.deleteParkedServerRows()
    }

    override suspend fun heldKeys(): ImmutableSet<String> = queries.selectHeldKeys().awaitAsList().toImmutableSet()

    override suspend fun heldTombstoneKeys(): ImmutableSet<String> =
        queries.selectHeldRows().awaitAsList().filter { isTombstone(it.body) }.map { it.row_key }.toImmutableSet()

    private fun toParkedRow(rowKey: String, rev: Long, body: String, reason: String, appVersion: String) =
        ParkedRow(rowKey, rev.takeIf { it != NO_REV }, body, ParkReason.valueOf(reason), appVersion)

    private fun isSame(stored: ParkedRow, row: ParkedRow): Boolean =
        stored.rev == row.rev && stored.source == row.source && stored.reason == row.reason && stored.appVersion == row.appVersion

    /** Looks at the field alone, as the server rules do: the rest of a parked row may be unreadable. */
    private fun isTombstone(serverRow: String): Boolean {
        val row = catch({ Json.parseToJsonElement(serverRow) }) { _: SerializationException -> JsonNull }
        val deletedAt = (row as? JsonObject)?.get("deletedAt")
        return deletedAt != null && deletedAt !is JsonNull
    }

    private companion object {
        /** The column is NOT NULL. Real revisions start at 1, so no code may see this one and compare with it. */
        const val NO_REV = 0L
    }
}
