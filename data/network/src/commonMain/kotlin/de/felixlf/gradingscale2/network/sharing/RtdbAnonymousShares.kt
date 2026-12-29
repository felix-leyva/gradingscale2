package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sharing.AnonymousShares
import de.felixlf.gradingscale2.entities.sharing.HandOverResult
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.serialization.json.JsonObject

/**
 * [AnonymousShares] over the Realtime Database REST interface. It acts as the anonymous session alone. The server refuses a
 * request as a whole and does not say for which line, so after a refusal each item goes in a request of its own: one line
 * which it never takes cannot keep the others back.
 */
internal class RtdbAnonymousShares(
    private val connection: SharedConnection,
    private val urls: RtdbSharedUrls,
    private val ownLines: AnonymousLines,
) : AnonymousShares {
    override suspend fun handOver(toUid: String): Either<SharingError, HandOverResult> = either {
        val identity = connection.anonymousWriter().bind()
        // Another kind of session in this place is not "what was shared without an account", and nothing moves to itself.
        if (!identity.waitsForReview || identity.uid == toUid) {
            HandOverResult.Nothing
        } else {
            handOver(identity, toUid)
        }
    }

    private suspend fun Raise<SharingError>.handOver(identity: SharingIdentity, toUid: String): HandOverResult {
        val found = ownLines.look(identity).bind()
        return if (found.movable.isEmpty() || isTaken(identity, toUid, found.movable)) {
            resultOf(found, allTaken = true)
        } else {
            oneByOne(identity, toUid)
        }
    }

    /** Looked at once more: an item may be gone or held since the first look. */
    private suspend fun Raise<SharingError>.oneByOne(identity: SharingIdentity, toUid: String): HandOverResult {
        val found = ownLines.look(identity).bind()
        val taken = found.movable.map { (id, line) -> isTaken(identity, toUid, mapOf(id to line)) }
        return resultOf(found, allTaken = taken.all { it })
    }

    /** False if the server refused. Without an answer nobody knows, and the next call looks at what is left. */
    private suspend fun Raise<SharingError>.isTaken(
        identity: SharingIdentity,
        toUid: String,
        lines: Map<ShareId, JsonObject>,
    ): Boolean {
        val answer = connection.patch(identity, SharedRequests.handOver(identity.uid, toUid, lines))
        if (answer == null || answer.isTransient) raise(SharingError.Unreachable)
        return answer.isSuccess
    }

    private fun resultOf(found: FoundLines, allTaken: Boolean): HandOverResult = when {
        !allTaken || found.hasHeld -> HandOverResult.Partly
        found.movable.isEmpty() -> HandOverResult.Nothing
        else -> HandOverResult.Done
    }
}
