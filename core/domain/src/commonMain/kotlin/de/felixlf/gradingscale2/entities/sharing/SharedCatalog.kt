package de.felixlf.gradingscale2.entities.sharing

import arrow.core.Either
import kotlinx.collections.immutable.ImmutableList

/**
 * Public copies of grade scales and rubrics on the server (sharing §2 and §3 in the design repository). Reading works
 * without an account; [publish] and [remove] act as the account if one is signed in, else as the anonymous session.
 */
interface SharedCatalog {
    /**
     * Safe to call again with the same [NewShare]: a publish whose answer was lost is not made twice. A [ShareId] belongs
     * to one unchanged [NewShare]; edited content needs a new id, or the call succeeds with the old content online.
     */
    suspend fun publish(share: NewShare): Either<SharingError, PublishedShare>

    /** Also Right when the item is already gone. Only the identity which shared can remove. */
    suspend fun remove(id: ShareId): Either<SharingError, Unit>

    /** The listed items of one country, newest first. Filtering by text is up to the caller, with [SearchKey]. */
    suspend fun search(type: SharedType, country: String): Either<SharingError, ImmutableList<SharedEntry>>

    suspend fun item(id: ShareId): Either<SharingError, SharedItem>

    /** What the current identity shared, newest first. Items which are gone are left out. */
    suspend fun mine(): Either<SharingError, ImmutableList<OwnShare>>

    /** Needs no account and no ownership. An item which is gone is [SharingError.NotFound]. */
    suspend fun report(id: ShareId, reason: ReportReason): Either<SharingError, ReportReceipt>

    /**
     * Reports whoever shared the item. Like [report]: anonymous session, no account. [by] is the code the reader saw. An
     * item which is gone, or whose id now holds someone else's item, is [SharingError.NotFound].
     */
    suspend fun reportPerson(id: ShareId, by: SharerCode, reason: ReportReason): Either<SharingError, ReportReceipt>
}
