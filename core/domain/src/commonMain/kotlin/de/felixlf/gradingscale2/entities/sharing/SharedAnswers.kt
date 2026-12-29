package de.felixlf.gradingscale2.entities.sharing

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

/** Reads what the server answers under `/shared/v1`. Anyone can share, so nothing in an answer is trusted. */
object SharedAnswers {
    fun item(id: ShareId, answer: JsonElement): Either<SharingError, SharedItem> = either {
        ensure(answer !is JsonNull) { SharingError.NotFound }
        val item = ensureNotNull(answer as? JsonObject) { SharingError.Unreadable }
        val typeName = ensureNotNull(item.text("type")) { SharingError.Unreadable }
        val type = ensureNotNull(SharedType.entries.firstOrNull { it.wireName == typeName }) { SharingError.NewerApp }
        val version = ensureNotNull(item.number("v")) { SharingError.Unreadable }
        ensure(version <= type.payloadVersion) { SharingError.NewerApp }
        val metaFields = ensureNotNull(item["meta"] as? JsonObject) { SharingError.Unreadable }
        val meta = ensureNotNull(meta(metaFields)) { SharingError.Unreadable }
        val content = item.text("payload")?.let { SharedPayloadCodec.decode(type, it) }
        SharedItem(
            id = id,
            meta = meta,
            content = ensureNotNull(content) { SharingError.Unreadable },
            createdAt = ensureNotNull(item.number("createdAt")) { SharingError.Unreadable },
            listed = (item["listed"] as? JsonPrimitive)?.booleanOrNull == true,
            by = ensureNotNull(metaFields.sharerCode()) { SharingError.Unreadable },
        )
    }

    /** The entries of one index query, newest first. A damaged one is left out; the others stay. */
    fun entries(type: SharedType, answer: JsonElement): ImmutableList<SharedEntry> =
        (answer as? JsonObject).orEmpty()
            .mapNotNull { (key, value) -> entry(type, key, value) }
            .sortedWith(compareByDescending<SharedEntry> { it.createdAt }.thenBy { it.id.value })
            .toImmutableList()

    /** The ids in the owner's list. */
    fun ownIds(ownList: JsonElement): ImmutableList<ShareId> =
        (ownList as? JsonObject).orEmpty().keys.mapNotNull(ShareId::parseOrNull).toImmutableList()

    /**
     * The owner's list, newest first. [listedById] says, for each item which still exists, whether it is in search: a
     * line without one is left out, like a damaged one.
     */
    fun ownShares(ownList: JsonElement, listedById: Map<ShareId, Boolean>): ImmutableList<OwnShare> =
        (ownList as? JsonObject).orEmpty()
            .mapNotNull { (key, value) -> ownShare(key, value, listedById) }
            .sortedWith(compareByDescending<OwnShare> { it.createdAt }.thenBy { it.id.value })
            .toImmutableList()

    /** When the newest entry of the owner's list was made, null for an empty list. */
    fun newestCreatedAt(ownList: JsonElement): Long? =
        (ownList as? JsonObject).orEmpty().values.mapNotNull { (it as? JsonObject)?.number("createdAt") }.maxOrNull()

    private fun entry(type: SharedType, key: String, value: JsonElement): SharedEntry? {
        val id = ShareId.parseOrNull(key) ?: return null
        val fields = value as? JsonObject ?: return null
        return SharedEntry(
            id = id,
            type = type,
            country = fields.text("country") ?: return null,
            name = fields.text("name") ?: return null,
            city = fields.text("city"),
            subject = fields.text("subject"),
            count = fields.number("count")?.toInt(),
            levelCount = fields.number("levelCount")?.toInt(),
            createdAt = fields.number("createdAt") ?: return null,
            by = fields.sharerCode() ?: return null,
        )
    }

    private fun ownShare(key: String, value: JsonElement, listedById: Map<ShareId, Boolean>): OwnShare? {
        val id = ShareId.parseOrNull(key) ?: return null
        val listed = listedById[id] ?: return null
        val fields = value as? JsonObject ?: return null
        val typeName = fields.text("type")
        return OwnShare(
            id = id,
            type = SharedType.entries.firstOrNull { it.wireName == typeName } ?: return null,
            name = fields.text("name") ?: return null,
            country = fields.text("country") ?: return null,
            city = fields.text("city"),
            createdAt = fields.number("createdAt") ?: return null,
            waitsForReview = !listed,
        )
    }

    private fun meta(fields: JsonObject): ShareMeta? = ShareMeta(
        country = fields.text("country") ?: return null,
        name = fields.text("name") ?: return null,
        language = fields.text("language"),
        city = fields.text("city"),
        subject = fields.text("subject"),
        sharedBy = fields.text("sharedBy"),
    )

    private fun JsonObject.sharerCode(): SharerCode? = text("by")?.let(SharerCode::parseOrNull)

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.number(key: String): Long? = (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
}
