package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedAnswers
import de.felixlf.gradingscale2.entities.sharing.SharedByAccount
import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/**
 * [AccountShares] over the Realtime Database REST interface. Every request is made with the token of the account it is about,
 * proven again for each operation, so a sign-in which ended in between stops the next one.
 */
internal class RtdbAccountShares(
    private val connection: SharedConnection,
    private val urls: RtdbSharedUrls,
    private val removal: SharedRemoval,
    private val codes: SharerCodes,
) : AccountShares {
    override val isConfigured: Boolean = true

    /** One failed read fails the whole list: "not seen" must not become "nothing there". */
    override suspend fun list(uid: String): Either<SharingError, SharedByAccount> = either {
        val identity = connection.account(uid).bind()
        val ownList = connection.read(identity, urls.ownList(uid)).bind()
        ensure(ownList is JsonObject || ownList == JsonNull) { SharingError.Unreadable }
        val (items, leftovers) = existenceOf(identity, SharedAnswers.ownIds(ownList))
            .map { (id, exists) -> id to exists.bind() }
            .partition { (_, exists) -> exists }
        SharedByAccount(
            items = items.map { it.first }.toImmutableSet(),
            leftovers = leftovers.map { it.first }.toImmutableSet(),
        )
    }

    override suspend fun stop(uid: String, id: ShareId): Either<SharingError, Unit> = either {
        removal.remove(connection.account(uid).bind(), id).bind()
    }

    /** Read back after any failure: the answer can be lost, and another device of the account may have done it meanwhile. */
    override suspend fun retireSharer(uid: String): Either<SharingError, Unit> = either {
        val identity = connection.account(uid).bind()
        val code = codes.of(identity).bind()
        val answer = connection.patch(identity, SharedRequests.retire(uid, code))
        if (answer == null || !answer.isSuccess) {
            val isRetired = code != null && codes.of(identity).bind() == null
            ensure(isRetired) { answer?.error() ?: SharingError.Unreachable }
        }
    }

    private suspend fun existenceOf(identity: SharingIdentity, ids: List<ShareId>) = coroutineScope {
        ids.map { id -> async { id to connection.read(identity, urls.createdAt(id)).map { it != JsonNull } } }.awaitAll()
    }
}
