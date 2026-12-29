package de.felixlf.gradingscale2.entities.sharing

import arrow.core.Either
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** The bodies of the multi-path `PATCH`es on `/shared/v1`, which the server accepts or refuses as a whole. */
object SharedRequests {
    private val serverTime = buildJsonObject { put(".sv", "timestamp") }

    fun prepare(share: NewShare): Either<SharingError, PreparedShare> = SharePreparation.prepare(share)

    fun isCountry(code: String): Boolean = SharePreparation.isCountry(code)

    /**
     * The item, its owner, the owner's list, the rate entry and the search entry: in the index, or in `pending` while it
     * [waitsForReview]. Fields without a value are not sent, because the server compares the entries with the item.
     */
    fun publish(share: PreparedShare, uid: String, waitsForReview: Boolean): JsonObject = buildJsonObject {
        val id = share.id.value
        put("items/$id", item(share, listed = !waitsForReview))
        if (waitsForReview) {
            put("pending/$id", entry(share, type = share.type.wireName))
        } else {
            put("index/${share.type.wireName}/$id", entry(share, type = null))
        }
        put("owners/$id", uid)
        put("byOwner/$uid/$id", ownEntry(share))
        putJsonObject("rate/$uid") {
            put("at", serverTime)
            put("id", id)
        }
    }

    /** One report of [uid] about the item; the time is the server's. */
    fun report(uid: String, id: ShareId, reason: ReportReason): JsonObject = buildJsonObject {
        putJsonObject("reports/${id.value}/$uid") {
            put("reason", reason.wireName)
            put("at", serverTime)
        }
    }

    /** Stop sharing. It names both index types, so no type is needed. */
    fun removal(uid: String, id: ShareId): JsonObject = JsonObject(mapOf("items/${id.value}" to JsonNull) + leftovers(uid, id))

    /** Everything but the item, for one which is already gone. */
    fun leftovers(uid: String, id: ShareId): JsonObject = JsonObject(
        SharedType.entries.associate { "index/${it.wireName}/${id.value}" to JsonNull } +
            mapOf("pending/${id.value}" to JsonNull, "owners/${id.value}" to JsonNull) +
            ownListEntry(uid, id),
    )

    /** Only the line in the owner's list, which its owner can always delete. */
    fun ownListEntry(uid: String, id: ShareId): JsonObject = JsonObject(mapOf("byOwner/$uid/${id.value}" to JsonNull))

    /**
     * Gives the items of [lines] from the owner [fromUid] to [toUid]. [lines] are the entries of the owner's list exactly as
     * read, because the server compares them with the items. Whether an item is listed or waits for review does not change.
     */
    fun handOver(fromUid: String, toUid: String, lines: Map<ShareId, JsonObject>): JsonObject = JsonObject(
        lines.flatMap { (id, line) ->
            listOf(
                "owners/${id.value}" to JsonPrimitive(toUid),
                "byOwner/$fromUid/${id.value}" to JsonNull,
                "byOwner/$toUid/${id.value}" to line,
            )
        }.toMap(),
    )

    private fun item(share: PreparedShare, listed: Boolean): JsonObject = buildJsonObject {
        put("type", share.type.wireName)
        putJsonObject("meta") {
            val meta = share.meta
            put("country", meta.country)
            put("name", meta.name)
            putIfPresent("language", meta.language)
            putIfPresent("city", meta.city)
            putIfPresent("subject", meta.subject)
            putIfPresent("sharedBy", meta.sharedBy)
            put(if (share.type == SharedType.Rubrics) "criteriaCount" else "gradeCount", share.count)
            share.levelCount?.let { put("levelCount", it) }
        }
        put("payload", share.payload)
        put("v", share.type.payloadVersion)
        put("createdAt", serverTime)
        put("listed", listed)
    }

    private fun entry(share: PreparedShare, type: String?): JsonObject = buildJsonObject {
        val meta = share.meta
        type?.let { put("type", it) }
        put("country", meta.country)
        put("name", meta.name)
        putIfPresent("city", meta.city)
        putIfPresent("subject", meta.subject)
        put("nameKey", SearchKey.of(meta.name))
        putIfPresent("cityKey", meta.city?.let(SearchKey::of))
        putIfPresent("subjectKey", meta.subject?.let(SearchKey::of))
        put("count", share.count)
        share.levelCount?.let { put("levelCount", it) }
        put("createdAt", serverTime)
    }

    private fun ownEntry(share: PreparedShare): JsonObject = buildJsonObject {
        put("type", share.type.wireName)
        put("country", share.meta.country)
        put("name", share.meta.name)
        putIfPresent("city", share.meta.city)
        put("createdAt", serverTime)
    }

    private fun JsonObjectBuilder.putIfPresent(key: String, value: String?) {
        value?.let { put(key, JsonPrimitive(it)) }
    }
}
