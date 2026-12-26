package de.felixlf.gradingscale2.spike.s0

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/**
 * Listens wherever the control server of the real-server check says and reports what arrives. The URL
 * and its token travel over loopback only and are never logged.
 */
suspend fun runAgent(control: String, platform: String) {
    val controlClient = HttpClient()
    val streamClient = probeClient()
    val instructions = Instructions(controlClient, "$control/next?platform=$platform")
    var done = -1
    while (true) {
        val next = instructions.current()
        if (next.stop) break
        val url = next.url
        if (url == null || next.generation == done) {
            delay(1.seconds)
            continue
        }
        val report: suspend (Observation) -> Unit = { observation ->
            val body = Json.encodeToString(AgentReport(platform, next.generation, observation.what, observation.detail))
            controlClient.post("$control/report") { setBody(body) }
        }
        listen(streamClient, url, instructions, next.generation, report)
        done = next.generation
    }
    controlClient.close()
    streamClient.close()
}

private suspend fun listen(
    client: HttpClient,
    url: String,
    instructions: Instructions,
    generation: Int,
    report: suspend (Observation) -> Unit,
) = coroutineScope {
    val scenario = Scenario(limit = 3.hours, idleLimit = 75.seconds, onObservation = report) {
        it.saw("auth_revoked") || it.saw("cancel")
    }
    val stream = launch {
        probeStream(client, url, scenario)
        report(Observation(0, "stream-over"))
    }
    while (stream.isActive) {
        delay(1.seconds)
        if (instructions.current().generation != generation) stream.cancel()
    }
}

private class Instructions(private val client: HttpClient, private val url: String) {
    private var last = AgentInstruction()

    suspend fun current(): AgentInstruction = try {
        Json.decodeFromString<AgentInstruction>(client.get(url).bodyAsText()).also { last = it }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (unreachable: Throwable) {
        last
    }
}
