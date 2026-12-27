package de.felixlf.gradingscale2.entities.sync

import arrow.core.Either
import kotlinx.serialization.json.JsonObject

/**
 * A row read from the server. The envelope is kept when this app cannot read the [content], for example a row of a
 * newer app: it has to be parked with its `rev` and [schema], and must not hold the cursor back.
 *
 * [content] is `null` for a tombstone, except for a class: its tombstone keeps the class so that it can be restored.
 */
data class ServerRow(
    val rowKey: String,
    val schema: Int,
    val rev: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val by: String,
    val content: Either<DecodeProblem, SyncItem?>,
    /** The row as the server sent it, for `sync_parked`: a newer app version may read what this one cannot. */
    val source: JsonObject,
) {
    /** Without [source]: it holds names, also of a row whose [content] is only a problem. */
    override fun toString(): String = "ServerRow(rowKey=$rowKey, schema=$schema, rev=$rev, updatedAt=$updatedAt, " +
        "deletedAt=$deletedAt, by=$by, content=$content)"
}
