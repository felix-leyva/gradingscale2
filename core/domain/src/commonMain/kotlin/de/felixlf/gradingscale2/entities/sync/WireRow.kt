package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.json.JsonObject

/**
 * A row as this app writes it: [fields] holds everything the item decides (`c`, `s`, `deletedAt: null`, `p1`–`p3`,
 * `v`). `rev`, `updatedAt` and `by` belong to the write and are added when a batch is built.
 */
data class WireRow(
    val key: String,
    val fields: JsonObject,
)
