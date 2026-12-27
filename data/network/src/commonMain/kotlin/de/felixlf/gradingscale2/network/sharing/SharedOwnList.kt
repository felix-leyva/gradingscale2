package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedAnswers
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * "My shared items". The list itself does not say whether an item is still online or waits for review, so each item is
 * asked too. A list with a failed question fails as a whole: a line must not vanish because of a bad connection.
 */
internal class SharedOwnList(private val connection: SharedConnection, private val urls: RtdbSharedUrls) {
    suspend fun mine(): Either<SharingError, ImmutableList<OwnShare>> = either {
        val identity = connection.writer().bind().identity
        val ownList = read(identity, urls.ownList(identity.uid))
        ensure(ownList is JsonObject || ownList == JsonNull) { SharingError.Unreadable }
        SharedAnswers.ownShares(ownList, listedById(identity, SharedAnswers.ownIds(ownList)))
    }

    /** Items which are gone have no entry. */
    private suspend fun Raise<SharingError>.listedById(identity: SharingIdentity, ids: List<ShareId>): Map<ShareId, Boolean> {
        val answers = coroutineScope {
            ids.map { id -> async { id to either { read(identity, urls.listed(id)) } } }.awaitAll()
        }
        return answers.mapNotNull { (id, answer) -> listed(answer.bind())?.let { id to it } }.toMap()
    }

    private fun Raise<SharingError>.listed(answer: JsonElement): Boolean? {
        if (answer == JsonNull) return null
        return (answer as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull ?: raise(SharingError.Unreadable)
    }

    private suspend fun Raise<SharingError>.read(identity: SharingIdentity, url: String): JsonElement {
        val response = connection.get(identity, url) ?: raise(SharingError.Unreachable)
        ensure(response.isSuccess) { response.error() }
        return response.json() ?: raise(SharingError.Unreadable)
    }
}
