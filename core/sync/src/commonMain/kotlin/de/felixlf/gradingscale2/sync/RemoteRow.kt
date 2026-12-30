package de.felixlf.gradingscale2.sync

import arrow.core.raise.catch
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.ServerRow
import de.felixlf.gradingscale2.entities.sync.SyncRowDecoder
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import de.felixlf.gradingscale2.entities.sync.transport.UnreadableRow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** One version of a server row, just pulled or taken from `sync_parked`. Not a data class: [source] holds names. */
internal class RemoteRow private constructor(
    val rowKey: String,
    /** Null if this app cannot read it; then `sync_row` cannot know the row either. */
    val key: RowKey?,
    /** Null if the row has no readable one. */
    val rev: Long?,
    schema: Int?,
    val content: RemoteContent,
    /** The whole row as the server sent it. */
    val source: JsonElement,
) {
    /** This app reads the row, but drops the fields it does not know. */
    val isNewerSchema: Boolean = key != null && schema != null && schema > key.collection.schema

    /** Also one that this app cannot read: it may be a version that brings the row back. */
    val isAlive: Boolean = content !is RemoteContent.Tombstone

    companion object {
        /** Nobody's name, so a notice says "another device". The restore script signs its rows the same way. */
        private const val NO_DEVICE = "restore"

        /** Stands for the tombstone that the server does not have. */
        fun missing(rowKey: String, key: RowKey) = RemoteRow(
            rowKey = rowKey,
            key = key,
            rev = KnownRow.NO_REV,
            schema = null,
            content = RemoteContent.Tombstone(key, KnownRow.NO_REV, NO_DEVICE, keptItem = null),
            source = JsonNull,
        )

        fun of(row: ServerRow): RemoteRow {
            val key = RowKeyCodec.decode(row.rowKey).getOrNull()
            return RemoteRow(row.rowKey, key, row.rev, row.schema, contentOf(row, key), row.source)
        }

        fun of(row: UnreadableRow): RemoteRow = withoutEnvelope(row.rowKey, row.rev, row.source)

        /** Read again from the source: another app version may understand it. */
        fun of(entry: ParkedRow): RemoteRow {
            val source = catch({ Json.parseToJsonElement(entry.source) }) { _: SerializationException -> JsonPrimitive(entry.source) }
            return SyncRowDecoder.decode(entry.rowKey, source)
                .fold(ifLeft = { withoutEnvelope(entry.rowKey, entry.rev, source) }, ifRight = { of(it) })
        }

        private fun withoutEnvelope(rowKey: String, rev: Long?, source: JsonElement) = RemoteRow(
            rowKey = rowKey,
            key = RowKeyCodec.decode(rowKey).getOrNull(),
            rev = rev,
            schema = null,
            content = RemoteContent.Unreadable,
            source = source,
        )

        private fun contentOf(row: ServerRow, key: RowKey?): RemoteContent = when {
            row.deletedAt == null -> row.content.getOrNull()?.let { RemoteContent.Upsert(it, row.rev, row.by) } ?: RemoteContent.Unreadable
            key == null || !isOfCollection(row, key) -> RemoteContent.Unreadable
            else -> RemoteContent.Tombstone(key, row.rev, row.by, keptItem = row.content.getOrNull())
        }

        /** A tombstone needs no content, so only a wrong `c` leaves open which row was deleted. */
        private fun isOfCollection(row: ServerRow, key: RowKey): Boolean =
            (row.source["c"] as? JsonPrimitive)?.content == key.collection.wireName
    }
}
