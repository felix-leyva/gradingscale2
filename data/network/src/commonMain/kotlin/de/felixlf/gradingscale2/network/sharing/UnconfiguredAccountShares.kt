package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedByAccount
import de.felixlf.gradingscale2.entities.sharing.SharingError

/** Of a build without sharing: it sends nothing and asks for no token. */
internal object UnconfiguredAccountShares : AccountShares {
    override val isConfigured: Boolean = false

    override suspend fun list(uid: String): Either<SharingError, SharedByAccount> = SharingError.Disabled.left()

    override suspend fun stop(uid: String, id: ShareId): Either<SharingError, Unit> = SharingError.Disabled.left()

    override suspend fun retireSharer(uid: String): Either<SharingError, Unit> = SharingError.Disabled.left()
}
