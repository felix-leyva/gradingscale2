package de.felixlf.gradingscale2.sync.setup

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.DecodeProblem
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.ServerRow
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.UnreadableRow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Server rows as a pull returns them. */
internal object AccountFixtures {
    fun alive(item: SyncItem, rev: Long = 1, schema: Int = item.key.collection.schema) =
        row(item.key, rev, schema, deletedAt = null, content = item.right())

    fun tombstone(key: RowKey, rev: Long = 1, schema: Int = key.collection.schema, kept: SyncItem? = null) =
        row(key, rev, schema, deletedAt = 1, content = kept.right())

    /** A row of a newer app: this one decodes it, but does not know all of its fields. */
    fun newer(item: SyncItem, rev: Long = 1) = alive(item, rev, schema = item.key.collection.schema + 1)

    /** A row whose content this app cannot even decode. */
    fun unreadable(key: RowKey, rev: Long = 1) =
        row(key, rev, key.collection.schema, deletedAt = null, content = DecodeProblem.MALFORMED.left())

    /** A row without a readable envelope; [rowKey] may be anything. */
    fun broken(rowKey: String, rev: Long? = null) = UnreadableRow(rowKey, DecodeProblem.BAD_ENVELOPE, rev, JsonNull)

    fun account(vararg rows: Any, broken: List<UnreadableRow> = emptyList()): AccountContent =
        AccountContent.of(listOf(page(rows.flatMap { rowsOf(it) }, broken.toImmutableList())))

    fun page(rows: List<ServerRow>, broken: ImmutableList<UnreadableRow> = persistentListOf()) =
        PullPage(rows.toImmutableList(), broken, nextSince = null, newestUpdatedAt = null)

    private fun rowsOf(part: Any): List<ServerRow> = when (part) {
        is ServerRow -> listOf(part)
        is SyncItem -> listOf(alive(part))
        is List<*> -> part.filterNotNull().flatMap { rowsOf(it) }
        else -> error("Not a row: $part")
    }

    private fun row(
        key: RowKey,
        rev: Long,
        schema: Int,
        deletedAt: Long?,
        content: arrow.core.Either<DecodeProblem, SyncItem?>,
    ) = ServerRow(
        rowKey = checkNotNull(RowKeyCodec.encode(key).getOrNull()),
        schema = schema,
        rev = rev,
        updatedAt = rev,
        deletedAt = deletedAt,
        by = "other",
        content = content,
        source = JsonObject(mapOf("c" to JsonPrimitive(key.collection.wireName))),
    )
}
