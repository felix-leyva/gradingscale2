package de.felixlf.gradingscale2.network.sharing

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** The part of [FakeSharedRules] about who shares: the claimed code, the accepted rules and the end of both. */
internal class FakeSharerRules(private val tree: FakeSharedTree) {
    /** The item carries the code of its publisher, claimed now or before, and the demanded rules are accepted. */
    fun allowsPublish(item: JsonObject, body: JsonObject, uid: String): Boolean {
        val stored = tree["shared/v1/publishers/$uid"]
        val claimed = body["publishers/$uid"]
        val by = item.getValue("meta").jsonObject["by"]
        val terms = body["terms/$uid"]?.jsonObject?.get("v") ?: tree["shared/v1/terms/$uid/v"]
        return by != null &&
            by == (claimed ?: stored) &&
            (claimed == null || (stored == JsonNull && allowsClaim(claimed, body, uid))) &&
            terms == demandedVersion() &&
            !isMarked(uid)
    }

    private fun allowsClaim(code: JsonElement, body: JsonObject, uid: String): Boolean {
        val path = "publisherUids/${(code as JsonPrimitive).content}"
        return !tree.exists("shared/v1/$path") && body[path] == JsonPrimitive(uid)
    }

    private fun demandedVersion(): JsonElement = tree["config/sharing/termsVersion"].takeIf { it != JsonNull } ?: JsonPrimitive(1)

    /** Only after the deletion marker, and the code goes from its uid and becomes a used one in the same request. */
    fun allowsRetire(body: JsonObject, uid: String): Boolean {
        val code = (tree["shared/v1/publishers/$uid"] as? JsonPrimitive)?.takeUnless { it == JsonNull }?.content
        val allowed = mapOf("terms/$uid" to JsonNull) +
            if (code == null) emptyMap() else mapOf("publishers/$uid" to JsonNull, "publisherUids/$code" to JsonPrimitive("retired"))
        return isMarked(uid) && (body == JsonObject(allowed) || body == JsonObject(mapOf("terms/$uid" to JsonNull)))
    }

    private fun isMarked(uid: String): Boolean = tree.exists("accountState/$uid")
}
