package de.felixlf.gradingscale2.network.sharing

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.http.toHttpDate
import io.ktor.util.date.GMTDate
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.time.Clock

/** The REST interface of the shared part of the database, in memory. */
class FakeSharedServer : SharedTestServer {
    private val tree = FakeSharedTree()
    private val rules = FakeSharedRules(tree)
    private val lock = Mutex()

    val requests = mutableListOf<HttpRequestData>()

    /** Tokens which the server answers with 401, like expired ones. */
    val refusedTokens = mutableSetOf<String>()

    /** Browsers do not show the `Date` header. */
    var sendsDate = true

    private val unreadable = listOf("publisherUids", "terms", "personReports", "reports", "pending")

    override val faults = SharedFaults()
    override val databaseUrl = "https://example.test/"
    override val client = HttpClient(MockEngine { request -> lock.withLock { answer(request) } }) {
        install(HttpTimeout)
        install(faults.plugin)
    }

    override suspend fun write(path: String, value: JsonElement) = lock.withLock { tree[path] = value }

    override suspend fun read(path: String): JsonElement = lock.withLock { tree[path] }

    private fun MockRequestHandleScope.answer(request: HttpRequestData): HttpResponseData {
        requests += request
        val path = request.url.encodedPath.trim('/').removeSuffix(".json")
        val token = request.url.parameters["auth"].orEmpty()
        val claims = TokenClaims.parse(token).takeUnless { token in refusedTokens } ?: return reply(null)
        return when {
            request.method == HttpMethod.Patch -> reply(patch(request, claims))
            path.startsWith("shared/v1/owners/") -> reply(tree[path].takeIf { it == JsonPrimitive(claims.uid) })
            path.startsWith("shared/v1/byOwner/") -> reply(tree[path].takeIf { path.split('/')[3] == claims.uid })
            path.startsWith("shared/v1/publishers/") -> reply(tree[path].takeIf { path.split('/')[3] == claims.uid })
            unreadable.any { path.startsWith("shared/v1/$it") } -> reply(null)
            path.startsWith("shared/v1/index/") -> reply(query(path, request.url.parameters["equalTo"].orEmpty().trim('"')))
            else -> reply(tree[path])
        }
    }

    /** Null for a refusal. */
    private fun patch(request: HttpRequestData, claims: TokenClaims): JsonElement? {
        val now = Clock.System.now().toEpochMilliseconds()
        val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
        if (!rules.allows(body, claims, now)) return null
        body.forEach { (path, value) -> tree["shared/v1/$path"] = atServerTime(value, now) }
        return JsonObject(emptyMap())
    }

    private fun atServerTime(value: JsonElement, now: Long): JsonElement = when {
        value !is JsonObject -> value
        ".sv" in value -> JsonPrimitive(now)
        else -> JsonObject(value.mapValues { atServerTime(it.value, now) })
    }

    private fun query(path: String, country: String): JsonElement = JsonObject(
        (tree[path] as? JsonObject).orEmpty().filterValues { it.jsonObject["country"] == JsonPrimitive(country) },
    )

    private fun MockRequestHandleScope.reply(body: JsonElement?): HttpResponseData {
        val date = if (sendsDate) headersOf(HttpHeaders.Date, GMTDate().toHttpDate()) else headersOf()
        return respond(
            content = (body ?: JsonNull).toString(),
            status = if (body == null) HttpStatusCode.Unauthorized else HttpStatusCode.OK,
            headers = date,
        )
    }
}
