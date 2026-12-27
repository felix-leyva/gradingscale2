package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.SharingError
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** Stop sharing. An item which an admin removed can leave entries behind, which the owner then still can delete. */
internal class SharedRemoval(private val connection: SharedConnection, private val urls: RtdbSharedUrls) {
    suspend fun remove(id: ShareId): Either<SharingError, Unit> = either {
        val identity = connection.writer().bind().identity
        val answer = connection.patch(identity, SharedRequests.removal(identity.uid, id))
        when {
            answer != null && answer.isSuccess -> Unit
            answer == null || answer.isTransient ->
                ensure(isAbsent(identity, urls.createdAt(id)) && isAbsent(identity, urls.ownEntry(identity.uid, id))) {
                    SharingError.Unreachable
                }
            else -> removeLeftovers(identity, id)
        }
    }

    private suspend fun Raise<SharingError>.isAbsent(identity: SharingIdentity, url: String): Boolean {
        val answer = connection.get(identity, url)
        ensure(answer != null && answer.isSuccess) { SharingError.Unreachable }
        return answer.json() == JsonNull
    }

    private suspend fun Raise<SharingError>.removeLeftovers(identity: SharingIdentity, id: ShareId) {
        ensure(isAbsent(identity, urls.createdAt(id))) { SharingError.Rejected }
        val body = if (isOwner(identity, id)) {
            SharedRequests.leftovers(identity.uid, id)
        } else {
            SharedRequests.ownListEntry(identity.uid, id)
        }
        val answer = connection.patch(identity, body) ?: raise(SharingError.Unreachable)
        ensure(answer.isSuccess) { answer.error() }
    }

    private suspend fun Raise<SharingError>.isOwner(identity: SharingIdentity, id: ShareId): Boolean {
        val owner = connection.get(identity, urls.owner(id)) ?: raise(SharingError.Unreachable)
        if (owner.status == HttpStatusCode.Unauthorized) return false
        ensure(owner.isSuccess) { SharingError.Unreachable }
        return owner.json() == JsonPrimitive(identity.uid)
    }
}
