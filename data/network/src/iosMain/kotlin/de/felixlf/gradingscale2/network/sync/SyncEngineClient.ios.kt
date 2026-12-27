package de.felixlf.gradingscale2.network.sync

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin

internal actual fun syncEngineClient(config: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(Darwin) { config(this) }
