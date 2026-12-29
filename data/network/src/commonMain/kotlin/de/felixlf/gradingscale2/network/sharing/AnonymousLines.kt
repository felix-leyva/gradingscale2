package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedAnswers
import de.felixlf.gradingscale2.entities.sharing.SharingError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The own list of a session, as far as its lines can be handed over. A line without an item stays where it is: an entry has to
 * equal its item. One failed read fails the whole look, so that "not seen" never becomes "nothing there".
 */
internal class AnonymousLines(private val connection: SharedConnection, private val urls: RtdbSharedUrls) {
    suspend fun look(identity: SharingIdentity): Either<SharingError, FoundLines> = either {
        val ownList = connection.read(identity, urls.ownList(identity.uid)).bind()
        ensure(ownList is JsonObject || ownList == JsonNull) { SharingError.Unreadable }
        val states = coroutineScope {
            SharedAnswers.ownIds(ownList).map { id -> async { id to either { stateOf(identity, id) } } }.awaitAll()
        }.map { (id, state) -> id to state.bind() }
        val lines = ownList as? JsonObject
        FoundLines(
            movable = states.filter { it.second == LineState.Own }
                .mapNotNull { (id, _) -> (lines?.get(id.value) as? JsonObject)?.let { id to it } }
                .toMap(),
            hasHeld = states.any { it.second == LineState.Held },
        )
    }

    private suspend fun Raise<SharingError>.stateOf(identity: SharingIdentity, id: ShareId): LineState =
        if (connection.read(identity, urls.createdAt(id)).bind() == JsonNull) LineState.WithoutItem else ownerState(identity, id)

    /** The rules show an owner entry to its own uid only; to everybody else, also while an item is held, they answer 401. */
    private suspend fun Raise<SharingError>.ownerState(identity: SharingIdentity, id: ShareId): LineState {
        val answer = connection.get(identity, urls.owner(id)) ?: raise(SharingError.Unreachable)
        if (answer.status == HttpStatusCode.Unauthorized) return LineState.Held
        ensure(answer.isSuccess) { answer.error() }
        return if (answer.json() == JsonPrimitive(identity.uid)) LineState.Own else LineState.Held
    }

    private enum class LineState { Own, Held, WithoutItem }
}
