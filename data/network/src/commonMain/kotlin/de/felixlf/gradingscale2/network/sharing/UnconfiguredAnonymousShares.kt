package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.sharing.AnonymousShares
import de.felixlf.gradingscale2.entities.sharing.HandOverResult
import de.felixlf.gradingscale2.entities.sharing.SharingError

/** Of a build without sharing: it sends nothing and asks for no token. */
internal object UnconfiguredAnonymousShares : AnonymousShares {
    override suspend fun handOver(toUid: String): Either<SharingError, HandOverResult> = SharingError.Disabled.left()
}
