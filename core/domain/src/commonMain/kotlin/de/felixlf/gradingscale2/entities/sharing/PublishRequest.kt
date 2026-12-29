package de.felixlf.gradingscale2.entities.sharing

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** The body of a publish. See [SharedRequests.publish]. */
internal object PublishRequest {
    val serverTime = buildJsonObject { put(".sv", "timestamp") }

    /**
     * The item, its owner, the owner's list, the rate entry, the acceptance of the rules and the search entry: in the
     * index, or in `pending` while it [waitsForReview]. Fields without a value are not sent, because the server compares
     * the entries with the item.
     */
    fun of(share: PreparedShare, uid: String, waitsForReview: Boolean, sharer: Sharer, rulesVersion: Int): JsonObject = buildJsonObject {
        val id = share.id.value
        val by = sharer.code
        put("items/$id", item(share, by, listed = !waitsForReview))
        if (waitsForReview) {
            put("pending/$id", entry(share, by, type = share.type.wireName))
        } else {
            put("index/${share.type.wireName}/$id", entry(share, by, type = null))
        }
        put("owners/$id", uid)
        put("byOwner/$uid/$id", ownEntry(share))
        putJsonObject("rate/$uid") {
            put("at", serverTime)
            put("id", id)
        }
        putJsonObject("terms/$uid") {
            put("v", rulesVersion)
            put("at", serverTime)
        }
        if (sharer.isNew) {
            put("publishers/$uid", by.value)
            put("publisherUids/${by.value}", uid)
        }
    }

    private fun item(share: PreparedShare, by: SharerCode, listed: Boolean): JsonObject = buildJsonObject {
        put("type", share.type.wireName)
        putJsonObject("meta") {
            val meta = share.meta
            put("country", meta.country)
            put("name", meta.name)
            put("by", by.value)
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

    private fun entry(share: PreparedShare, by: SharerCode, type: String?): JsonObject = buildJsonObject {
        val meta = share.meta
        type?.let { put("type", it) }
        put("country", meta.country)
        put("name", meta.name)
        put("by", by.value)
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
