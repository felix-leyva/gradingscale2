package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * What other devices have written to an account, past the rules of the server, so that a test can also hold what a newer app
 * or a bug would write. Each write has its own time, unless it is part of a [batch]. Times are 20 s apart, more than the
 * overlap of a pull: a row comes again only if a test wants it.
 */
internal class ServerAccount(val server: FakeSyncServer, private val uid: String = "uid-1") {
    var now: Long = 1_800_000_000_000
        private set
    private var isInBatch = false

    init {
        setEpoch(1)
    }

    fun setEpoch(epoch: Long?) = write("meta/epoch", epoch?.let(::JsonPrimitive) ?: JsonNull)

    fun setLastWrite(time: Long?) = write("meta/lastWrite", time?.let(::JsonPrimitive) ?: JsonNull)

    fun put(item: SyncItem, rev: Long, schema: Int = 1, extra: Map<String, JsonElement> = emptyMap()) {
        val row = checkNotNull(SyncRowEncoder.encode(item).getOrNull())
        val content = JsonObject(row.fields.getValue("v") as JsonObject + extra)
        putRaw(row.key) { JsonObject(row.fields + envelope(rev, it) + ("s" to JsonPrimitive(schema)) + ("v" to content)) }
    }

    fun put(items: List<SyncItem>, rev: Long) = batch { items.forEach { put(it, rev) } }

    fun delete(key: RowKey, rev: Long, kept: SyncItem? = null, schema: Int = 1, by: String = "laptop") = putRaw(encoded(key)) { time ->
        val tombstone = buildJsonObject {
            put("c", key.collection.wireName)
            put("s", schema)
            put("deletedAt", time)
            kept?.let { put("v", checkNotNull(SyncRowEncoder.encode(it).getOrNull()).fields.getValue("v")) }
        }
        JsonObject(tombstone + envelope(rev, time) + ("by" to JsonPrimitive(by)))
    }

    /** [row] gets the time it is written at. */
    fun putRaw(rowKey: String, row: (time: Long) -> JsonElement) {
        if (!isInBatch) now += 20_000
        write("rows/$rowKey", row(now))
        setLastWrite(now)
    }

    /** All rows share one time. */
    fun batch(writes: ServerAccount.() -> Unit) {
        now += 20_000
        isInBatch = true
        writes()
        isInBatch = false
    }

    fun row(key: RowKey): JsonObject = server.read("users/$uid/rows/${encoded(key)}") as JsonObject

    private fun write(path: String, value: JsonElement) = server.write("users/$uid/$path", value)

    companion object {
        fun envelope(rev: Long, time: Long): Map<String, JsonElement> =
            mapOf("rev" to JsonPrimitive(rev), "updatedAt" to JsonPrimitive(time), "by" to JsonPrimitive("laptop"))

        fun encoded(key: RowKey): String = checkNotNull(RowKeyCodec.encode(key).getOrNull())

        fun encoded(collection: SyncCollectionType, vararg ids: String): String = encoded(SyncRowSamples.key(collection, *ids))
    }
}
