package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.coroutines.CompletableDeferred

/** Records what was published and refuses what the real one refuses. A [gate] holds every call until it completes. */
internal class FakeSharedCatalog : SharedCatalog {
    val published = mutableListOf<NewShare>()
    var failure: SharingError? = null
    var waitsForReview = false
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun publish(share: NewShare): Either<SharingError, PublishedShare> {
        published += share
        gate?.await()
        SharedRequests.prepare(share).onLeft { return Either.Left(it) }
        return failure?.let { Either.Left(it) } ?: PublishedShare(share.id, waitsForReview).right()
    }

    override suspend fun remove(id: ShareId) = error("Not used")

    override suspend fun search(type: SharedType, country: String) = error("Not used")

    override suspend fun item(id: ShareId) = error("Not used")
}
