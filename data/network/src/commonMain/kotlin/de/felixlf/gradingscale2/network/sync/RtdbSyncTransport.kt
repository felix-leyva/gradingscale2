package de.felixlf.gradingscale2.network.sync

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.network.AccountService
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
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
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
        val status = attempt {
            client.patch(urls.user) {
                authorize(token.value, RequestLimits.Rows)
                contentType(ContentType.Application.Json)
                setBody(batch.body)
            }.status
        }
        return pushOutcome(status)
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

    override fun doorbell(): Flow<DoorbellSignal> = doorbellSignals(RtdbDoorbellStream(client, urls.lastWrite, uid, accounts))

    private suspend fun read(
        url: String,
        limits: RequestLimits,
        query: HttpRequestBuilder.() -> Unit = {},
    ): Either<TransportError, JsonElement> = either {
        val token = accounts.syncToken(uid).bind()
        val answer = attempt {
            val response: HttpResponse = client.get(url) {
                authorize(token.value, limits)
                query()
            }
            response.status to response.bodyAsText()
        } ?: raise(TransportError.Unreachable)
        val (status, body) = answer
        if (!status.isSuccess()) raise(readError(status))
        parse(body) ?: raise(TransportError.BadAnswer)
    }

    private fun HttpRequestBuilder.authorize(idToken: String, limits: RequestLimits) {
        parameter("auth", idToken)
        timeout {
            requestTimeoutMillis = limits.requestMillis
            socketTimeoutMillis = limits.socketMillis
        }
    }

    /** Only statuses which say that this request wrote nothing count as a refusal; after any other the ack has to tell. */
    private fun pushOutcome(status: HttpStatusCode?): PushOutcome = when {
        status == null -> PushOutcome.Unclear
        status.isSuccess() -> PushOutcome.Committed
        status in refusals -> PushOutcome.Refused
        else -> PushOutcome.Unclear
    }

    private fun readError(status: HttpStatusCode): TransportError = when {
        status == HttpStatusCode.Unauthorized || status == HttpStatusCode.Forbidden -> TransportError.Refused
        status == HttpStatusCode.RequestTimeout || status == HttpStatusCode.TooManyRequests || status.value >= 500 ->
            TransportError.Unreachable
        else -> TransportError.BadAnswer
    }

    private fun parse(body: String): JsonElement? = try {
        Json.parseToJsonElement(body)
    } catch (_: SerializationException) {
        null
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
