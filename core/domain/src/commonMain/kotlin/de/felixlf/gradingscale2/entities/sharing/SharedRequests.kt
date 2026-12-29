package de.felixlf.gradingscale2.entities.sharing

import arrow.core.Either
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** The bodies of the multi-path `PATCH`es on `/shared/v1`, which the server accepts or refuses as a whole. */
object SharedRequests {
    fun prepare(share: NewShare): Either<SharingError, PreparedShare> = SharePreparation.prepare(share)

    fun isCountry(code: String): Boolean = SharePreparation.isCountry(code)

    /**
     * What an identity [uid] sends to share. With a new [sharer] it also claims the code, and it always accepts the
     * [rulesVersion] the server asks for.
     */
    fun publish(share: PreparedShare, uid: String, waitsForReview: Boolean, sharer: Sharer, rulesVersion: Int): JsonObject =
        PublishRequest.of(share, uid, waitsForReview, sharer, rulesVersion)

    /** One report of [uid] about the item; the time is the server's. */
    fun report(uid: String, id: ShareId, reason: ReportReason): JsonObject = buildJsonObject {
        putJsonObject("reports/${id.value}/$uid") {
            put("reason", reason.wireName)
            put("at", PublishRequest.serverTime)
        }
    }

    /** One report of [uid] about whoever shared the item, by the code [by] the item carries. */
    fun reportPerson(uid: String, id: ShareId, by: SharerCode, reason: ReportReason): JsonObject = buildJsonObject {
        putJsonObject("personReports/${id.value}/$uid") {
            put("by", by.value)
            put("reason", reason.wireName)
            put("at", PublishRequest.serverTime)
        }
    }

    /** Ends what a deleted account shared as, in one request, as the rules demand. Without a [code] only the acceptance goes. */
    fun retire(uid: String, code: SharerCode?): JsonObject = buildJsonObject {
        put("terms/$uid", JsonNull)
        if (code != null) {
            put("publishers/$uid", JsonNull)
            put("publisherUids/${code.value}", "retired")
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
}
