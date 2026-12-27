package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ReportReceipt
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.SharingError
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonNull

/**
 * A report is always sent with the anonymous session: it needs no ownership, so it works signed out and with an expired
 * account, and signing in or out cannot make a second one.
 */
internal class SharedReporting(private val connection: SharedConnection, private val urls: RtdbSharedUrls) {
    suspend fun report(id: ShareId, reason: ReportReason): Either<SharingError, ReportReceipt> = either {
        val identity = connection.anonymousWriter().bind()
        val answer = connection.patch(identity, SharedRequests.report(identity.uid, id, reason))
            ?: raise(SharingError.Unreachable)
        if (answer.isSuccess) {
            ReportReceipt.Sent
        } else {
            // The server answers 401 for every refusal. With a proven token and a well-formed report, two are left: the
            // item is gone, or this user already reported this version of it.
            ensure(answer.status == HttpStatusCode.Unauthorized) { answer.error() }
            refusal(identity, id).bind()
        }
    }

    private suspend fun refusal(identity: SharingIdentity, id: ShareId): Either<SharingError, ReportReceipt> = either {
        val item = connection.get(identity, urls.createdAt(id)) ?: raise(SharingError.Unreachable)
        ensure(item.isSuccess) { SharingError.Unreachable }
        val createdAt = item.json() ?: raise(SharingError.Unreachable)
        ensure(createdAt != JsonNull) { SharingError.NotFound }
        ReportReceipt.AlreadyReported
    }
}
