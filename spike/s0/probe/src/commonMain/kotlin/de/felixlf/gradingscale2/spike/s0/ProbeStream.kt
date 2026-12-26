package de.felixlf.gradingscale2.spike.s0

import io.ktor.client.HttpClient
import io.ktor.client.plugins.sse.SSEClientException
import io.ktor.client.plugins.sse.sse
import io.ktor.client.statement.bodyAsText
import io.ktor.sse.ServerSentEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.TimeSource

/** One run per scenario; the log of events and timings is the evidence, identical on all four engines. */
suspend fun probeStream(client: HttpClient, url: String, scenario: Scenario): List<Observation> {
    val started = TimeSource.Monotonic.markNow()
    val log = mutableListOf<Observation>()
    suspend fun note(what: String, detail: String = "") {
        val observation = Observation(started.elapsedNow().inWholeMilliseconds, what, redact(detail))
        log += observation
        scenario.onObservation(observation)
    }
    val finished = withTimeoutOrNull(scenario.limit) {
        try {
            client.sse(url) {
                note("open", call.response.status.value.toString())
                @OptIn(FlowPreview::class)
                val events = incoming.produceIn(this)
                var first = true
                while (!scenario.until(log)) {
                    if (!readNext(events, scenario, ::note)) break
                    if (first) {
                        first = false
                        launch { scenario.onFirstEvent() }
                    }
                }
                events.cancel()
            }
        } catch (error: CancellationException) {
            // Ktor cancels the session when the predicate ends it; our own limit is rethrown.
            if (!scenario.until(log)) throw error
        } catch (error: SSEClientException) {
            note("error", describe(error))
        } catch (error: Throwable) {
            note("error", causes(error))
        }
    }
    if (finished == null) note("limit", "nothing ended the stream within ${scenario.limit}")
    return log
}

/** Returns false once the stream is over or the watchdog gave up. */
@OptIn(ExperimentalCoroutinesApi::class)
private suspend fun readNext(
    events: ReceiveChannel<ServerSentEvent>,
    scenario: Scenario,
    note: suspend (String, String) -> Unit,
): Boolean {
    val idle = scenario.idleLimit
    val next = if (idle == null) events.receiveCatching() else withTimeoutOrNull(idle) { events.receiveCatching() }
    if (next == null) {
        note("idle", "watchdog after $idle")
        return false
    }
    val event = next.getOrNull()
    if (event == null) {
        val cause = next.exceptionOrNull()
        if (cause == null) note("end", "") else note("error", causes(cause))
        return false
    }
    note(event.event ?: "message", event.data.orEmpty())
    return true
}

/** The type the app would have to tell a timeout from a cancellation by sits further down the chain. */
private fun causes(error: Throwable): String = generateSequence(error) { it.cause }
    .take(4)
    .joinToString(" <- ") { "${it::class.simpleName}: ${it.message?.take(120)}" }

private suspend fun describe(error: SSEClientException): String {
    val response = error.response
    val body = try {
        response?.bodyAsText()
    } catch (unreadable: CancellationException) {
        "unreadable (${unreadable.message})"
    } catch (unreadable: Throwable) {
        "unreadable (${unreadable::class.simpleName})"
    }
    return "status=${response?.status?.value} body=$body cause=${error.cause?.let { it::class.simpleName }} message=${error.message}"
}
