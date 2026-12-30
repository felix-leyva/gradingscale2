package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ReportReceipt
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred

/** Records what was asked and refuses what the real one refuses. A [gate] holds every call until it completes. */
internal class FakeSharedCatalog : SharedCatalog {
    val published = mutableListOf<NewShare>()
    var failure: SharingError? = null
    var waitsForReview = false
    var gate: CompletableDeferred<Unit>? = null

    /** Holds an answer of [mine] which was made before. */
    var listGate: CompletableDeferred<Unit>? = null
    var listings = 0
    var receipt = ReportReceipt.Sent
    val shares = mutableListOf<OwnShare>()
    val removed = mutableListOf<ShareId>()
    val reports = mutableListOf<Pair<ShareId, ReportReason>>()
    val personReports = mutableListOf<Triple<ShareId, SharerCode, ReportReason>>()

    override suspend fun publish(share: NewShare): Either<SharingError, PublishedShare> {
        published += share
        gate?.await()
        SharedRequests.prepare(share).onLeft { return Either.Left(it) }
        return failure?.let { Either.Left(it) } ?: PublishedShare(share.id, waitsForReview).right()
    }

    override suspend fun remove(id: ShareId): Either<SharingError, Unit> {
        removed += id
        val outcome = failure
        gate?.await()
        if (outcome != null) return Either.Left(outcome)
        shares.removeAll { it.id == id }
        return Unit.right()
    }

    override suspend fun mine(): Either<SharingError, ImmutableList<OwnShare>> {
        listings++
        val answer = shares.toImmutableList()
        val outcome = failure
        listGate?.await()
        return outcome?.let { Either.Left(it) } ?: answer.right()
    }

    override suspend fun report(id: ShareId, reason: ReportReason): Either<SharingError, ReportReceipt> {
        reports += id to reason
        gate?.await()
        return failure?.let { Either.Left(it) } ?: receipt.right()
    }

    override suspend fun reportPerson(id: ShareId, by: SharerCode, reason: ReportReason): Either<SharingError, ReportReceipt> {
        personReports += Triple(id, by, reason)
        gate?.await()
        return failure?.let { Either.Left(it) } ?: receipt.right()
    }

    override suspend fun search(type: SharedType, country: String) = error("Not used")

    override suspend fun item(id: ShareId) = error("Not used")
}
