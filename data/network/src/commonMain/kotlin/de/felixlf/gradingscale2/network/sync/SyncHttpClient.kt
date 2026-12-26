package de.felixlf.gradingscale2.network.sync

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.sse.SSE
import io.ktor.http.HttpHeaders

internal const val SYNC_CONNECT_TIMEOUT_MS = 10_000L

/**
 * Ktor adds its catch-all `Accept` next to the event-stream one, and the database then answers plain JSON instead of a
 * stream (measured in spike S0). Every answer here is JSON or a stream, so the catch-all is not needed.
 */
private val NoCatchAllAccept = createClientPlugin("NoCatchAllAccept") {
    on(Send) { request ->
        request.headers.remove(HttpHeaders.Accept)
        proceed(request)
    }
}

/**
 * Sync has its own client (architecture §13.1). No `FirebaseAuthPlugin`: it repeats every request after a 401 and may
 * send an anonymous token. No `Logging`: the URL carries the token and the bodies carry pupil names.
 */
internal fun provideSyncHttpClient(): HttpClient = syncEngineClient { configureSyncClient() }

internal fun HttpClientConfig<*>.configureSyncClient() {
    install(SSE)
    install(NoCatchAllAccept)
    install(HttpTimeout) { connectTimeoutMillis = SYNC_CONNECT_TIMEOUT_MS }
}
