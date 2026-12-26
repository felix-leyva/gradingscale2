@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.spike.s0

import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private fun pageSearch(): String = js("window.location.search")

private fun pageOrigin(): String = js("window.location.origin")

/** `?mode=agent` listens for the real-server check; otherwise the local scenarios run and are posted back. */
fun main() {
    MainScope().launch {
        if ("mode=agent" in pageSearch()) {
            runAgent(pageOrigin(), "web")
        } else {
            val rows = runSseSuite(ProbeServers.at("127.0.0.1", "web"))
            val report = WebReport(rows, failedScenarios(rows))
            HttpClient().use { it.post("${pageOrigin()}/report") { setBody(Json.encodeToString(report)) } }
        }
    }
}
