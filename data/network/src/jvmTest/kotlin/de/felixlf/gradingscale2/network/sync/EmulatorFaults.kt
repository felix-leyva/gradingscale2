package de.felixlf.gradingscale2.network.sync

import io.ktor.client.HttpClient
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import io.ktor.http.contentType
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/** Loses, drops or holds the next request of the transports, as a bad network does. */
class EmulatorFaults {
    enum class Fault { None, LoseAnswer, Drop, Hold }

    private val requests = AtomicInteger()

    @Volatile
    private var fault = Fault.None

    @Volatile
    private var held: HeldRequest? = null

    val requestCount: Int get() = requests.get()

    fun next(next: Fault) {
        fault = next
    }

    val plugin = createClientPlugin("EmulatorFaults") {
        on(Send) { request ->
            requests.incrementAndGet()
            val current = fault
            fault = Fault.None
            if (current == Fault.None) return@on proceed(request)
            if (current == Fault.LoseAnswer) proceed(request)
            if (current == Fault.Hold) {
                held = HeldRequest(request.url.buildString(), request.method, (request.body as TextContent).text)
            }
            throw IOException("No answer")
        }
    }

    suspend fun deliverHeld(client: HttpClient) {
        val late = checkNotNull(held) { "Nothing is held" }
        held = null
        client.request(late.url) {
            method = late.method
            contentType(ContentType.Application.Json)
            setBody(late.body)
        }
    }

    private class HeldRequest(val url: String, val method: HttpMethod, val body: String)
}
