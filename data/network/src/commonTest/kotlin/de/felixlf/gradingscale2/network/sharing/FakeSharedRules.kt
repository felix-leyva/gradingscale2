package de.felixlf.gradingscale2.network.sharing

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/**
 * The part of the `/shared/v1` rules which decides the outcomes the app has to tell apart. Field limits are not repeated:
 * the same contract runs against the real rules on the emulator.
 */
internal class FakeSharedRules(private val tree: FakeSharedTree) {
    private val sharers = FakeSharerRules(tree)

    fun allows(body: JsonObject, claims: TokenClaims, now: Long): Boolean {
        val published = body.entries.firstOrNull { it.key.startsWith("items/") && it.value != JsonNull }
        return if (published == null && body.keys.all { it.startsWith("reports/") || it.startsWith("personReports/") }) {
            body.all { (path, value) -> allowsReport(path, value.jsonObject, claims.uid) }
        } else if (published == null && "terms/${claims.uid}" in body) {
            sharers.allowsRetire(body, claims.uid)
        } else if (published == null && body.any { (path, value) -> path.startsWith("owners/") && value != JsonNull }) {
            body.all { (path, value) -> allowsHandOver(path, value, body, claims.uid) }
        } else if (published == null) {
            body.keys.all { allowsDelete(it, body, claims.uid) }
        } else {
            allowsPublish(published.key.removePrefix("items/"), body, claims, now)
        }
    }

    private fun allowsPublish(id: String, body: JsonObject, claims: TokenClaims, now: Long): Boolean {
        val uid = claims.uid
        val needsReview = claims.provider == "anonymous"
        val listed = (body.getValue("items/$id").jsonObject["listed"] as? JsonPrimitive)?.booleanOrNull
        val lastPublish = (tree["shared/v1/rate/$uid/at"] as? JsonPrimitive)?.longOrNull
        val owner = tree["shared/v1/owners/$id"]
        return !tree.exists("shared/v1/items/$id") &&
            listOf("index/gradeScales", "index/rubrics", "pending").none { tree.exists("shared/v1/$it/$id") } &&
            !isOff("enabled") &&
            !tree.exists("banned/$uid") &&
            !(needsReview && isOff("anonymousEnabled")) &&
            !(needsReview && (listed != false || body.keys.any { it.startsWith("index/") })) &&
            (lastPublish == null || lastPublish < now - RATE_LIMIT_MILLIS) &&
            (owner == JsonNull || owner == JsonPrimitive(uid)) &&
            sharers.allowsPublish(body.getValue("items/$id").jsonObject, body, uid)
    }

    /** The present owner gives an item away: `owners` and both lists, and the new line has to equal the item. */
    private fun allowsHandOver(path: String, value: JsonElement, body: JsonObject, uid: String): Boolean {
        val id = path.substringAfterLast('/')
        val isOwner = tree["shared/v1/owners/$id"] == JsonPrimitive(uid)
        val to = path.split('/')[1]
        return when {
            path.startsWith("owners/") -> isOwner
            value == JsonNull -> to == uid
            else -> isOwner && body["owners/$id"] == JsonPrimitive(to) && equalsItem(value.jsonObject, id)
        }
    }

    private fun equalsItem(line: JsonObject, id: String): Boolean = mapOf(
        "type" to "type",
        "country" to "meta/country",
        "name" to "meta/name",
        "city" to "meta/city",
        "createdAt" to "createdAt",
    ).all { (field, place) -> (line[field] ?: JsonNull) == tree["shared/v1/items/$id/$place"] }

    /** One report per user and version of an item; one about the person has to name the code of the item. */
    private fun allowsReport(path: String, report: JsonObject, uid: String): Boolean {
        val (_, id, reporter) = path.split('/')
        val createdAt = (tree["shared/v1/items/$id/createdAt"] as? JsonPrimitive)?.longOrNull ?: return false
        val reportedAt = (tree["shared/v1/$path/at"] as? JsonPrimitive)?.longOrNull
        val isAboutItsSharer = path.startsWith("reports/") || report["by"] == tree["shared/v1/items/$id/meta/by"]
        return reporter == uid && isAboutItsSharer && (reportedAt == null || reportedAt < createdAt)
    }

    private fun allowsDelete(path: String, body: JsonObject, uid: String): Boolean {
        val node = path.substringBefore('/')
        val id = path.substringAfterLast('/')
        val isOwner = tree["shared/v1/owners/$id"] == JsonPrimitive(uid)
        return when (node) {
            "items" -> isOwner && tree.exists("shared/v1/items/$id")
            "index", "pending" -> isOwner
            "owners" -> isOwner && (!tree.exists("shared/v1/items/$id") || "items/$id" in body)
            "byOwner" -> path == "byOwner/$uid/$id"
            else -> false
        }
    }

    private fun isOff(switch: String): Boolean = (tree["config/sharing/$switch"] as? JsonPrimitive)?.booleanOrNull == false

    private companion object {
        const val RATE_LIMIT_MILLIS = 30_000L
    }
}
