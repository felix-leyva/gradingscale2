package de.felixlf.gradingscale2.spike.s0

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.sse.SSE
import io.ktor.http.HttpHeaders

/** What has to be set so a silent stream ends and a quiet one does not. No Logging plugin: the URL carries the token. */
enum class ClientSettings { DEFAULT, SOCKET_TIMEOUT }

/**
 * Ktor adds its catch-all `Accept` next to the event-stream one, and the database (seen on the
 * emulator) then answers plain JSON instead of a stream. This client only streams and writes, so the
 * catch-all goes from every request; the event-stream one travels with the SSE request body.
 */
private val EventStreamAcceptOnly = createClientPlugin("EventStreamAcceptOnly") {
    on(Send) { request ->
        request.headers.remove(HttpHeaders.Accept)
        proceed(request)
    }
}

fun probeClient(
    settings: ClientSettings = ClientSettings.SOCKET_TIMEOUT,
    eventStreamAcceptOnly: Boolean = true,
): HttpClient = HttpClient {
    install(SSE)
    if (eventStreamAcceptOnly) install(EventStreamAcceptOnly)
    if (settings == ClientSettings.SOCKET_TIMEOUT) {
        install(HttpTimeout) {
            socketTimeoutMillis = 60_000
            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
        }
    }
}
