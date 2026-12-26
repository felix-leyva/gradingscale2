package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.syncToken
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.sse.SSEClientException
import io.ktor.client.plugins.sse.sse
import io.ktor.client.plugins.timeout
import io.ktor.client.request.parameter
import io.ktor.client.request.url
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow

/**
 * Server-sent events on `meta/lastWrite`, with the settings of spike S0: no request timeout, and a socket timeout above
 * the 30 s keep-alive, because OkHttp's default ends a quiet stream. Without a token nothing is opened.
 */
internal class RtdbDoorbellStream(
    private val client: HttpClient,
    private val lastWriteUrl: String,
    private val uid: String,
    private val accounts: AccountService,
) : DoorbellStream {
    override fun connect(forceRefresh: Boolean): Flow<StreamEvent> = channelFlow {
        val token = accounts.syncToken(uid, forceRefresh).getOrNull() ?: return@channelFlow
        try {
            client.sse(
                request = {
                    url(lastWriteUrl)
                    parameter("auth", token.value)
                    timeout {
                        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                        socketTimeoutMillis = SOCKET_TIMEOUT_MS
                    }
                },
            ) {
                incoming.collect { send(StreamEvent.of(it.event)) }
            }
        } catch (refused: SSEClientException) {
            if (refused.response?.status == HttpStatusCode.Unauthorized) send(StreamEvent.Unauthorized)
        }
    }

    private companion object {
        const val SOCKET_TIMEOUT_MS = 60_000L
    }
}
