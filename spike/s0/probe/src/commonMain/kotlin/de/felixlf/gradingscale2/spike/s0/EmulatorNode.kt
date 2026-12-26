package de.felixlf.gradingscale2.spike.s0

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay
import kotlin.io.encoding.Base64
import kotlin.time.Clock

/** The listened node on the emulator: rules, seeding and writes of one platform's own namespace. */
class EmulatorNode(private val client: HttpClient, private val origin: String, private val namespace: String) {

    val token = unsignedToken()

    fun stream(path: String) = "$origin/$path.json?ns=$namespace&auth=$token"

    suspend fun rules(readable: Boolean) = send(
        HttpMethod.Put,
        ".settings/rules.json",
        """{"rules":{"node":{".read":"${if (readable) "auth != null" else "false"}",".write":"auth != null"}}}""",
    )

    suspend fun put(path: String, json: String) = send(HttpMethod.Put, "$path.json", json)

    suspend fun patch(path: String, json: String) = send(HttpMethod.Patch, "$path.json", json)

    private suspend fun send(method: HttpMethod, path: String, json: String) {
        repeat(20) {
            val response = client.request("$origin/$path?ns=$namespace") {
                this.method = method
                header("Authorization", "Bearer owner")
                setBody(json)
            }
            if (response.status == HttpStatusCode.OK) return
            // A namespace that is just being created answers 404 now and then.
            check(response.status == HttpStatusCode.NotFound) { "Emulator: ${response.status} ${response.bodyAsText()}" }
            delay(100)
        }
        error("Emulator kept answering 404 for $path")
    }

    private fun unsignedToken(): String {
        val now = Clock.System.now().epochSeconds
        val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
        fun part(json: String) = encoder.encode(json.encodeToByteArray())
        val claims = """{"iss":"https://securetoken.google.com/demo-gradingscale","aud":"demo-gradingscale",""" +
            """"sub":"s0","user_id":"s0","iat":$now,"exp":${now + 3600},"firebase":{"sign_in_provider":"google.com"}}"""
        return "${part("""{"alg":"none","typ":"JWT"}""")}.${part(claims)}."
    }
}
