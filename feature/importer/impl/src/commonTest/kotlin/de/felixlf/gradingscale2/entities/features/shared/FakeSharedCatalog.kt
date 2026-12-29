package de.felixlf.gradingscale2.entities.features.shared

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
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred

/** The reading side of the catalogue; a test can hold an answer back with [hold] and fail with [error]. */
internal class FakeSharedCatalog : SharedCatalog {
    val entries = mutableListOf<SharedEntry>()
    val items = mutableMapOf<ShareId, SharedItem>()
    var error: SharingError? = null
    var hold: CompletableDeferred<Unit>? = null
    val searches = mutableListOf<Pair<SharedType, String>>()
    val asked = mutableListOf<ShareId>()

    override suspend fun search(type: SharedType, country: String): Either<SharingError, ImmutableList<SharedEntry>> {
        searches += type to country
        hold?.await()
        return error?.left() ?: entries.filter { it.type == type && it.country == country }.toImmutableList().right()
    }

    override suspend fun item(id: ShareId): Either<SharingError, SharedItem> {
        asked += id
        hold?.await()
        return error?.left() ?: items[id]?.right() ?: SharingError.NotFound.left()
    }

    override suspend fun publish(share: NewShare): Either<SharingError, PublishedShare> = SharingError.Disabled.left()

    override suspend fun remove(id: ShareId): Either<SharingError, Unit> = SharingError.Disabled.left()

    override suspend fun mine() = error("Not used")

    override suspend fun report(id: ShareId, reason: ReportReason) = error("Not used")

    override suspend fun reportPerson(id: ShareId, by: SharerCode, reason: ReportReason) = error("Not used")
}
