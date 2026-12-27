package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedAnswers
import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.SharingError
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * Publishing and what a failed one means. The server answers a refusal with a bare 401, and a publish whose answer was
 * lost may be online, so the outcome is read back before an error is reported.
 */
internal class SharedPublishing(
    private val connection: SharedConnection,
    private val urls: RtdbSharedUrls,
    private val recent: RecentPublish,
) {
    suspend fun publish(share: NewShare): Either<SharingError, PublishedShare> = either {
        val prepared = SharedRequests.prepare(share).bind()
        val writer = connection.writer().bind()
        val identity = writer.identity
        ensure(isOpenTo(writer.switches, identity)) { SharingError.Disabled }
        val body = SharedRequests.publish(prepared, identity.uid, identity.waitsForReview)
        val answer = connection.patch(identity, body)
        if (answer != null && answer.isSuccess) {
            committed(identity, prepared.id, identity.waitsForReview)
        } else {
            readBack(identity, prepared.id, refused = answer != null && !answer.isTransient)
        }
    }

    /** A missing switch means "on". */
    private fun isOpenTo(switches: JsonObject, identity: SharingIdentity): Boolean =
        !switches.isOff("enabled") && !(identity.waitsForReview && switches.isOff("anonymousEnabled"))

    private fun JsonObject.isOff(switch: String): Boolean = (this[switch] as? JsonPrimitive)?.booleanOrNull == false

    private fun committed(identity: SharingIdentity, id: ShareId, waitsForReview: Boolean): PublishedShare {
        recent.note(identity.uid)
        return PublishedShare(id, waitsForReview)
    }

    private suspend fun Raise<SharingError>.readBack(identity: SharingIdentity, id: ShareId, refused: Boolean): PublishedShare {
        val listed = storedListing(identity, id)
        if (listed != null) return committed(identity, id, waitsForReview = !listed)
        ensure(refused) { SharingError.Unreachable }
        raise(if (isTooSoon(identity)) SharingError.TooSoon else SharingError.Rejected)
    }

    /** Whether the own item with [id] is listed; null if there is none. */
    private suspend fun Raise<SharingError>.storedListing(identity: SharingIdentity, id: ShareId): Boolean? {
        val owner = connection.get(identity, urls.owner(id)) ?: raise(SharingError.Unreachable)
        // The rules let only the owner read this node, so a 401 says "not yours".
        if (owner.status == HttpStatusCode.Unauthorized) return null
        ensure(owner.isSuccess) { SharingError.Unreachable }
        if (owner.json() != JsonPrimitive(identity.uid)) return null
        val listed = connection.get(identity, urls.listed(id))
        ensure(listed != null && listed.isSuccess) { SharingError.Unreachable }
        return (listed.json() as? JsonPrimitive)?.booleanOrNull
    }

    private suspend fun Raise<SharingError>.isTooSoon(identity: SharingIdentity): Boolean {
        if (recent.wasJustNow(identity.uid)) return true
        val ownList = connection.get(identity, urls.ownList(identity.uid))
        ensure(ownList != null && ownList.isSuccess) { SharingError.Unreachable }
        val newest = ownList.json()?.let(SharedAnswers::newestCreatedAt) ?: return false
        return recent.isWithinLimit(newest, ownList.serverTime)
    }
}
