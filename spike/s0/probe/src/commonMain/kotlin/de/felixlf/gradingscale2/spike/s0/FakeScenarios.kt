package de.felixlf.gradingscale2.spike.s0

import io.ktor.client.HttpClient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Close, redirect, cancel, auth_revoked and 401 against the fake server. */
suspend fun fakeScenarios(client: HttpClient, fake: String): List<Row> = listOf(
    reconnect(client, fake, "server closes, reconnect", "close", end = { it.saw("end") || it.saw("error") }),
    reconnect(client, fake, "auth_revoked, reconnect", "auth_revoked", end = { it.saw("auth_revoked") }),
    single(client, "307 redirect", "$fake/redirect.json?auth=old") { log -> log.any { "target" in it.detail } },
    single(client, "cancel", "$fake/cancel.json", done = { it.saw("cancel") }) { it.saw("cancel") },
    single(client, "401 on connect", "$fake/unauthorized.json") { log ->
        log.any { "status=401" in it.detail && "Permission denied" in it.detail }
    },
)

/**
 * A quiet stream has to live until the next keep-alive and a silent one has to fail within 75 s.
 * Each way of configuring the client is tried against both.
 */
suspend fun timeoutScenarios(fake: String): List<Row> = coroutineScope {
    val settings = listOf(
        TimeoutSetting("default", ClientSettings.DEFAULT, null),
        TimeoutSetting("socket-timeout 60s", ClientSettings.SOCKET_TIMEOUT, null),
        TimeoutSetting("default + 70s watchdog", ClientSettings.DEFAULT, 70.seconds),
    )
    settings.map { async { keepAlive(it, fake) } }.awaitAll() + settings.map { async { stall(it, fake) } }.awaitAll()
}

private data class TimeoutSetting(val name: String, val client: ClientSettings, val watchdog: Duration?)

private suspend fun keepAlive(setting: TimeoutSetting, fake: String): Row {
    val scenario = Scenario(limit = 45.seconds, idleLimit = setting.watchdog) { it.saw("keep-alive") }
    val log = probeClient(setting.client).use { probeStream(it, "$fake/keepalive.json", scenario) }
    return Row("keep-alive every 30s", setting.name, log.saw("keep-alive"), log)
}

private suspend fun stall(setting: TimeoutSetting, fake: String): Row {
    val scenario = Scenario(limit = 80.seconds, idleLimit = setting.watchdog)
    val log = probeClient(setting.client).use { probeStream(it, "$fake/stall.json", scenario) }
    val passed = log.saw("put") && log.any { (it.what == "error" || it.what == "idle") && it.millis <= 75_000 }
    return Row("silent stall", setting.name, passed, log)
}

private suspend fun reconnect(
    client: HttpClient,
    fake: String,
    name: String,
    path: String,
    end: (List<Observation>) -> Boolean,
): Row {
    val first = probeStream(client, "$fake/$path.json?auth=old", Scenario(limit = 10.seconds, until = end))
    val again = probeStream(client, "$fake/$path.json?auth=fresh", Scenario(limit = 10.seconds) { it.saw("put") })
    val passed = first.saw("put") && end(first) && again.any { it.what == "put" && "fresh" in it.detail }
    return Row(name, "socket-timeout 60s", passed, first + again)
}

private suspend fun single(
    client: HttpClient,
    name: String,
    url: String,
    done: (List<Observation>) -> Boolean = { it.saw("put") },
    passed: (List<Observation>) -> Boolean,
): Row {
    val log = probeStream(client, url, Scenario(limit = 10.seconds, until = done))
    return Row(name, "socket-timeout 60s", passed(log), log)
}
