package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ReportReceipt
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import de.felixlf.gradingscale2.entities.sharing.SharedItem
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.collections.immutable.ImmutableList

/** Of a build without a shared database: it sends nothing and asks for no token. */
internal object UnconfiguredSharedCatalog : SharedCatalog {
    override suspend fun publish(share: NewShare): Either<SharingError, PublishedShare> = SharingError.Disabled.left()

    override suspend fun remove(id: ShareId): Either<SharingError, Unit> = SharingError.Disabled.left()

    override suspend fun search(type: SharedType, country: String): Either<SharingError, ImmutableList<SharedEntry>> =
        SharingError.Disabled.left()

    override suspend fun item(id: ShareId): Either<SharingError, SharedItem> = SharingError.Disabled.left()

    override suspend fun mine(): Either<SharingError, ImmutableList<OwnShare>> = SharingError.Disabled.left()

    override suspend fun report(id: ShareId, reason: ReportReason): Either<SharingError, ReportReceipt> = SharingError.Disabled.left()

    override suspend fun reportPerson(id: ShareId, by: SharerCode, reason: ReportReason): Either<SharingError, ReportReceipt> =
        SharingError.Disabled.left()
}
