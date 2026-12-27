package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** What a batch says, read back from its text: the rows may have changed since it was frozen. Not a data class: it holds names. */
class FrozenBody private constructor(
    /** Whether this batch gives the account its epoch. */
    val createsEpoch: Boolean,
    private val contents: Map<String, JsonObject>,
) {
    /** The `v` that the batch writes for the row, null for a tombstone without one. */
    fun contentOf(rowKey: String): JsonObject? = contents[rowKey]

    internal companion object {
        private const val EPOCH_PATH = "meta/epoch"
        private const val ROWS = "rows/"
        private const val CONTENT = "v/"

        fun of(body: JsonObject): FrozenBody {
            val rows = body.filterKeys { it.startsWith(ROWS) }.mapKeys { (path, _) -> path.removePrefix(ROWS) }
            return FrozenBody(createsEpoch = EPOCH_PATH in body, contents = keptByTombstones(rows) + ofUpserts(rows))
        }

        private fun ofUpserts(rows: Map<String, JsonElement>): Map<String, JsonObject> = rows.entries
            .filter { (path, _) -> path.substringAfter('/', "").startsWith(CONTENT) }
            .groupBy { (path, _) -> path.substringBefore('/') }
            .mapValues { (_, fields) -> JsonObject(fields.associate { it.key.substringAfter("/$CONTENT") to it.value }) }

        private fun keptByTombstones(rows: Map<String, JsonElement>): Map<String, JsonObject> = rows.entries
            .mapNotNull { (rowKey, row) -> ((row as? JsonObject)?.get("v") as? JsonObject)?.let { rowKey to it } }
            .toMap()
    }
}
