package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ReportReceipt
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * A report is always sent with the anonymous session: it needs no ownership, so it works signed out and with an expired
 * account, and signing in or out cannot make a second one.
 */
internal class SharedReporting(private val connection: SharedConnection, private val urls: RtdbSharedUrls) {
    suspend fun report(id: ShareId, reason: ReportReason): Either<SharingError, ReportReceipt> =
        send({ uid -> SharedRequests.report(uid, id, reason) }) { identity -> ensureExists(identity, id) }

    /** [by] is the code the reader saw: under the same id there may be someone else's item by now. */
    suspend fun reportPerson(id: ShareId, by: SharerCode, reason: ReportReason): Either<SharingError, ReportReceipt> =
        send({ uid -> SharedRequests.reportPerson(uid, id, by, reason) }) { identity ->
            ensureExists(identity, id)
            ensure(read(identity, urls.sharerOf(id)) == JsonPrimitive(by.value)) { SharingError.NotFound }
        }

    /**
     * The server answers 401 for every refusal. With a proven token and a well-formed report, two are left: what is reported
     * is gone, which [ensureThere] raises, or this user already reported this version of it.
     */
    private suspend fun send(
        bodyOf: (uid: String) -> JsonObject,
        ensureThere: suspend Raise<SharingError>.(SharingIdentity) -> Unit,
    ): Either<SharingError, ReportReceipt> = either {
        val identity = connection.anonymousWriter().bind()
        val answer = connection.patch(identity, bodyOf(identity.uid)) ?: raise(SharingError.Unreachable)
        if (answer.isSuccess) {
            ReportReceipt.Sent
        } else {
            ensure(answer.status == HttpStatusCode.Unauthorized) { answer.error() }
            ensureThere(identity)
            ReportReceipt.AlreadyReported
        }
    }

    private suspend fun Raise<SharingError>.ensureExists(identity: SharingIdentity, id: ShareId) =
        ensure(read(identity, urls.createdAt(id)) != JsonNull) { SharingError.NotFound }

    private suspend fun Raise<SharingError>.read(identity: SharingIdentity, url: String): JsonElement {
        val answer = connection.get(identity, url)
        ensure(answer != null && answer.isSuccess) { SharingError.Unreachable }
        return answer.json() ?: raise(SharingError.Unreachable)
    }
}
