package de.felixlf.gradingscale2.network.sync

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

/**
 * The platform's engine. OkHttp sends a `PATCH` a second time by itself when a reused connection closes before the
 * answer, and the second copy of a committed batch is refused, so that retry is off. Darwin and the browser cannot be
 * told, which is why `PushOutcome.Refused` speaks for one request only.
 */
internal expect fun syncEngineClient(config: HttpClientConfig<*>.() -> Unit): HttpClient
