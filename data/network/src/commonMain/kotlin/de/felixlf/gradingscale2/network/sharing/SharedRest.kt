package de.felixlf.gradingscale2.network.sharing

import de.felixlf.gradingscale2.network.sync.attempt
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.fromHttpToGmtDate
import kotlinx.serialization.json.JsonObject

/** The two requests of sharing. Null means no answer; why is dropped, as it can quote the URL with the token. */
internal class SharedRest(private val client: HttpClient) {
    suspend fun get(url: String, token: String, query: HttpRequestBuilder.() -> Unit = {}): SharedResponse? = attempt {
        answer(
            client.get(url) {
                authorize(token, READ_MILLIS)
                query()
            },
        )
    }

    suspend fun patch(url: String, token: String, body: JsonObject): SharedResponse? = attempt {
        answer(
            client.patch(url) {
                authorize(token, PUBLISH_MILLIS)
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            },
        )
    }

    private suspend fun answer(response: HttpResponse): SharedResponse =
        SharedResponse(response.status, response.bodyAsText(), serverTime(response))

    private fun serverTime(response: HttpResponse): Long? = response.headers[HttpHeaders.Date]?.let { date ->
        runCatching { date.fromHttpToGmtDate().timestamp }.getOrNull()
    }

    private fun HttpRequestBuilder.authorize(token: String, limitMillis: Long) {
        parameter("auth", token)
        timeout {
            requestTimeoutMillis = limitMillis
            socketTimeoutMillis = limitMillis
        }
    }

    private companion object {
        const val READ_MILLIS = 15_000L

        /** A payload can be several hundred kilobytes. */
        const val PUBLISH_MILLIS = 60_000L
    }
}
