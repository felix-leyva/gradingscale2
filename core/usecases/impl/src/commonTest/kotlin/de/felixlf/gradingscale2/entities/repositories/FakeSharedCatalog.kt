package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import de.felixlf.gradingscale2.entities.sharing.SharedItem
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.collections.immutable.ImmutableList

internal class FakeSharedCatalog : SharedCatalog {
    var items: Map<ShareId, SharedItem> = emptyMap()
    var failure: SharingError? = null

    override suspend fun item(id: ShareId): Either<SharingError, SharedItem> =
        failure?.left() ?: items[id]?.right() ?: SharingError.NotFound.left()

    override suspend fun publish(share: NewShare): Either<SharingError, PublishedShare> = error("An import does not share")

    override suspend fun remove(id: ShareId): Either<SharingError, Unit> = error("An import does not remove")

    override suspend fun search(type: SharedType, country: String): Either<SharingError, ImmutableList<SharedEntry>> =
        error("An import does not search")

    override suspend fun mine() = error("Not used")

    override suspend fun report(id: ShareId, reason: ReportReason) = error("Not used")

    override suspend fun reportPerson(id: ShareId, by: SharerCode, reason: ReportReason) = error("Not used")
}
