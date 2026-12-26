package de.felixlf.gradingscale2.entities.sync

import arrow.core.Either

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
)
