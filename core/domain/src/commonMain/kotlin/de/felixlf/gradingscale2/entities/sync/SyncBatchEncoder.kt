package de.felixlf.gradingscale2.entities.sync

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import kotlinx.collections.immutable.ImmutableList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * The body of the one `PATCH` under `/users/{uid}` which carries rows, ack and doorbell together, so that the ack
 * proves the rows (§4.2). [FrozenBody] reads it back. The server rules and `firebase/test/support/sync.mjs` describe the same shape.
 */
object SyncBatchEncoder {
    internal val serverTime = JsonObject(mapOf(".sv" to JsonPrimitive("timestamp")))

    /** [createsEpoch]: the server has no `meta/epoch` yet. Writing it a second time is refused. */
    fun batch(
        deviceId: String,
        id: String,
        seq: Long,
        epoch: Long,
        createsEpoch: Boolean,
        rows: ImmutableList<RowWrite>,
    ): FrozenBatch {
        requireSyncDeviceId(deviceId)
        require(rows.distinctBy { it.key }.size == rows.size) { "A batch writes each row once" }
        val body = buildJsonObject {
            put("meta/lastWrite", serverTime)
            if (createsEpoch) put("meta/epoch", epoch)
            putAck(deviceId, id, seq, epoch)
            rows.forEach { putRow(it, deviceId) }
        }
        return FrozenBatch(id = id, seq = seq, body = body.toString())
    }

    /**
     * Spends the number of [batch] without rows, so that a late copy of it can never land (§4.2). It names itself in the ack,
     * by the id and not by the number: a copy of this database can use the same number, and nobody could tell the two apart
     * (#117). [epoch] is null while the server has none, because the first batch never arrived; the rules then want none in the
     * ack either.
     */
    fun burn(deviceId: String, batch: FrozenBatch, epoch: Long?): FrozenBatch {
        requireSyncDeviceId(deviceId)
        val id = burnIdOf(batch)
        val body = buildJsonObject { putAck(deviceId, id, batch.seq, epoch) }
        return FrozenBatch(id = id, seq = batch.seq, body = body.toString())
    }

    /** What the ack names after the [burn] of [batch]. */
    fun burnIdOf(batch: FrozenBatch): String = "burn-${batch.id}"

    /** The most that [row] adds to a body, in bytes. The paths of an upsert repeat its key for every field. */
    fun sizeOf(row: RowWrite, deviceId: String): Int =
        buildJsonObject { putRow(row, deviceId) }.toString().encodeToByteArray().size

    /** Reads back the body of a [batch]. `None`: the stored text is damaged. */
    fun read(body: String): Option<FrozenBody> = Option.catch { FrozenBody.of(Json.parseToJsonElement(body).jsonObject) }

    private fun JsonObjectBuilder.putAck(deviceId: String, id: String, seq: Long, epoch: Long?) {
        put("meta/acks/$deviceId/seq", seq)
        put("meta/acks/$deviceId/at", serverTime)
        if (epoch != null) put("meta/acks/$deviceId/epoch", epoch)
        put("meta/acks/$deviceId/batch", id)
    }

    private fun JsonObjectBuilder.putRow(row: RowWrite, deviceId: String) {
        when (row) {
            is RowWrite.Upsert -> upsertFields(row, deviceId).forEach { (path, value) -> put("rows/${row.key}/$path", value) }
            is RowWrite.Tombstone -> put("rows/${row.key}", tombstone(row, deviceId))
        }
    }

    private fun upsertFields(write: RowWrite.Upsert, deviceId: String): Map<String, JsonElement> {
        val fields = write.row.fields
        val content = (fields["v"] as? JsonObject).orEmpty().mapKeys { (name, _) -> "v/$name" }
        val envelope = mapOf("rev" to JsonPrimitive(write.rev), "updatedAt" to serverTime, "by" to JsonPrimitive(deviceId))
        return fields.filterKeys { it != "v" } + envelope + content
    }

    private fun tombstone(write: RowWrite.Tombstone, deviceId: String) = buildJsonObject {
        put("c", write.collection.wireName)
        put("s", write.collection.schema)
        put("rev", write.rev)
        put("updatedAt", serverTime)
        put("deletedAt", serverTime)
        put("by", deviceId)
        write.keptContent?.let { put("v", it) }
    }

    private fun JsonObject?.orEmpty(): Map<String, JsonElement> = this ?: emptyMap()
}
