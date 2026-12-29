package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedByAccount
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.sync.fake.FakeNetwork
import kotlinx.collections.immutable.toImmutableSet

/** [AccountShares] on the shares of an [OnlineWorld]: only with the session of the account, over the line of one device. */
internal class FakeAccountShares(
    private val online: OnlineWorld,
    private val accounts: AccountService,
    private val network: FakeNetwork,
    override val isConfigured: Boolean = true,
) : AccountShares {
    override suspend fun list(uid: String): Either<SharingError, SharedByAccount> = asAccount(uid) {
        val (items, leftovers) = online.linesOf(uid).partition { it !in online.leftovers }
        SharedByAccount(items.toImmutableSet(), leftovers.toImmutableSet()).right()
    }

    override suspend fun stop(uid: String, id: ShareId): Either<SharingError, Unit> = asAccount(uid) {
        if (id in online.held) SharingError.Rejected.left() else Unit.right().also { online.unshare(uid, id) }
    }

    override suspend fun retireSharer(uid: String): Either<SharingError, Unit> = asAccount(uid) {
        if (online.isMarked(uid)) Unit.right().also { online.retiredSharers += uid } else SharingError.Rejected.left()
    }

    private fun <T : Any> asAccount(uid: String, request: () -> Either<SharingError, T>): Either<SharingError, T> {
        if (accounts.session.value.signedInUid != uid) return SharingError.SignInNeeded.left()
        return if (network.isOnline.value) request() else SharingError.Unreachable.left()
    }
}
