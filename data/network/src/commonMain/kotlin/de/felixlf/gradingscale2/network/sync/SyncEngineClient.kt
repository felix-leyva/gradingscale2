package de.felixlf.gradingscale2.network.sync

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

/**
 * The platform's engine, set so that it does not send a request a second time by itself. OkHttp does that for a `PATCH`
 * when a reused connection closes before the answer, and the second copy of a committed batch is refused.
 */
internal expect fun syncEngineClient(config: HttpClientConfig<*>.() -> Unit): HttpClient
