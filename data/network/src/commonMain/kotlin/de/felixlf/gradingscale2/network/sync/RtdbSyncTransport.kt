package de.felixlf.gradingscale2.network.sync

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.getOrElse
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.DeviceEntryEncoder
import de.felixlf.gradingscale2.entities.sync.StudentDataTermsEncoder
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.requireSyncDeviceId
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.PullPager
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.ServerAnswers
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.ServerSyncConfig
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.entities.sync.transport.syncToken
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonElement

/** `SyncTransport` over the Realtime Database REST interface (architecture §6). */
internal class RtdbSyncTransport(
    private val client: HttpClient,
    databaseUrl: String,
    private val uid: String,
    private val deviceId: String,
    private val accounts: AccountService,
) : SyncTransport {
    private val urls = RtdbSyncUrls(databaseUrl, uid)

    init {
        requireSyncDeviceId(deviceId)
    }

    override suspend fun push(batch: FrozenBatch): PushOutcome {
        val token = accounts.syncToken(uid).getOrElse { return PushOutcome.NotSent(it) }
        return pushOutcome(attempt { patchUser(token.value, batch.body, RequestLimits.Rows).status })
    }

    override suspend fun meta(): Either<TransportError, ServerMeta> = either {
        ServerAnswers.meta(read(urls.meta, RequestLimits.Small).bind(), deviceId).bind()
    }

    override suspend fun config(): Either<TransportError, ServerSyncConfig> = either {
        ServerAnswers.config(read(urls.config, RequestLimits.Small).bind()).bind()
    }

    override suspend fun isAccountDeleting(): Either<TransportError, Boolean> = either {
        ServerAnswers.isAccountDeleting(read(urls.accountState, RequestLimits.Small).bind()).bind()
    }

    override suspend fun pull(since: Long, until: Long, limit: Int): Either<TransportError, PullPage> =
        PullPager.page(limit) { asked ->
            read(urls.rows, RequestLimits.Rows) {
                parameter("orderBy", "\"updatedAt\"")
                parameter("startAt", since)
                parameter("endAt", until)
                parameter("limitToFirst", asked)
            }
        }

    override suspend fun writeOwnDevice(device: DeviceDescription): Either<TransportError, Unit> =
        patchMeta(DeviceEntryEncoder.body(deviceId, device))

    override suspend fun removeOwnDevice(): Either<TransportError, Unit> = patchMeta(DeviceEntryEncoder.removal(deviceId))

    override suspend fun acceptTerms(version: Int): Either<TransportError, Unit> = patchMeta(StudentDataTermsEncoder.body(version))

    override fun doorbell(): Flow<DoorbellSignal> = doorbellSignals(RtdbDoorbellStream(client, urls.lastWrite, uid, accounts))

    private suspend fun patchMeta(body: String): Either<TransportError, Unit> =
        accounts.syncToken(uid).flatMap { token -> written { patchUser(token.value, body, RequestLimits.Small) } }

    private suspend fun patchUser(idToken: String, body: String, limits: RequestLimits): HttpResponse = client.patch(urls.user) {
        authorize(idToken, limits)
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun read(
        url: String,
        limits: RequestLimits,
        query: HttpRequestBuilder.() -> Unit = {},
    ): Either<TransportError, JsonElement> =
        accounts.syncToken(uid).flatMap { token -> client.readJson(url, token.value, limits, query) }

    /** Only statuses which say that this request wrote nothing count as a refusal; after any other the ack has to tell. */
    private fun pushOutcome(status: HttpStatusCode?): PushOutcome = when {
        status == null -> PushOutcome.Unclear
        status.isSuccess() -> PushOutcome.Committed
        status in refusals -> PushOutcome.Refused
        else -> PushOutcome.Unclear
    }

    private companion object {
        val refusals = setOf(
            HttpStatusCode.BadRequest,
            HttpStatusCode.Unauthorized,
            HttpStatusCode.Forbidden,
            HttpStatusCode.PayloadTooLarge,
        )
    }
}
