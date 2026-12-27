package de.felixlf.gradingscale2.network.sync

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RtdbAccountDeletionServerTest {
    private val requests = mutableListOf<HttpRequestData>()
    private val accounts = FakeAccountService.signedIn("teacher")
    private val marked = 200 to """{"deleting":1800000000000}"""
    private val notMarked = 200 to "null"

    /** Answers one after the other with status and body; a null fails the request. */
    private fun answering(vararg answers: Pair<Int, String>?): RtdbAccountDeletionServer {
        val left = ArrayDeque(answers.toList())
        val engine = MockEngine { request ->
            requests += request
            val (status, body) = left.removeFirst() ?: throw IllegalStateException("${request.url}")
            respond(body, HttpStatusCode.fromValue(status))
        }
        return RtdbAccountDeletionServer(HttpClient(engine) { configureSyncClient() }, "https://example.test/?ns=spare", accounts)
    }

    private fun sent() = requests.map { it.method to it.url.encodedPath }.also { requests.clear() }

    private fun timeouts(request: HttpRequestData) =
        request.getCapabilityOrNull(HttpTimeoutCapability)!!.let { it.requestTimeoutMillis to it.socketTimeoutMillis }

    private val write = HttpMethod.Put to "/accountState/teacher/deleting.json"
    private val read = HttpMethod.Get to "/accountState/teacher.json"
    private val delete = HttpMethod.Delete to "/users/teacher.json"

    @Test
    fun theMarkerIsTheTimeOfTheServer() = runTest {
        assertEquals(Unit.right(), answering(200 to "1").mark("teacher"))

        val request = requests.single()
        assertEquals(write, request.method to request.url.encodedPath)
        assertEquals("spare", request.url.parameters["ns"])
        assertEquals(accounts.token.getOrNull()?.value, request.url.parameters["auth"])
        assertEquals("""{".sv":"timestamp"}""", (request.body as TextContent).text)
        assertEquals(ContentType.Application.Json, request.body.contentType)
        assertEquals<Pair<Long?, Long?>>(15_000L to 15_000L, timeouts(request))
    }

    @Test
    fun theWholeTreeGoesInOneRequestWithoutASizeLimit() = runTest {
        assertEquals(Unit.right(), answering(204 to "").deleteData("teacher"))

        val request = requests.single()
        assertEquals(delete, request.method to request.url.encodedPath)
        assertEquals("spare", request.url.parameters["ns"])
        assertEquals(accounts.token.getOrNull()?.value, request.url.parameters["auth"])
        assertEquals("unlimited", request.url.parameters["writeSizeLimit"])
        assertEquals("silent", request.url.parameters["print"])
        assertEquals<Pair<Long?, Long?>>(120_000L to 60_000L, timeouts(request))
    }

    @Test
    fun onlyASuccessMeansThatTheDataIsGone() = runTest {
        listOf(200, 204, 299).forEach { assertEquals(Unit.right(), answering(it to "").deleteData("teacher"), "$it") }
        val failures = mapOf(
            199 to TransportError.BadAnswer,
            300 to TransportError.BadAnswer,
            307 to TransportError.BadAnswer,
            400 to TransportError.BadAnswer,
            413 to TransportError.BadAnswer,
            408 to TransportError.Unreachable,
            429 to TransportError.Unreachable,
            500 to TransportError.Unreachable,
            503 to TransportError.Unreachable,
        )
        failures.forEach { (status, error) ->
            requests.clear()
            assertEquals(error.left(), answering(status to "").deleteData("teacher"), "$status")
            assertEquals(listOf(delete), sent(), "$status")
        }
        assertEquals(TransportError.Unreachable.left(), answering(null).deleteData("teacher"))
        assertEquals(0, accounts.forcedRefreshes)
    }

    @Test
    fun aRefusedDeletionIsSentOnceMoreWithAFreshToken() = runTest {
        val fresh = AccountIdToken("teacher", "fresh")
        accounts.refreshedToken = fresh.right()

        assertEquals(Unit.right(), answering(401 to "", 204 to "").deleteData("teacher"))
        assertEquals("fresh", requests.last().url.parameters["auth"])
        assertEquals("unlimited", requests.last().url.parameters["writeSizeLimit"])
        assertEquals(listOf(delete, delete), sent())
        assertEquals(1, accounts.forcedRefreshes)

        assertEquals(TransportError.Refused.left(), answering(401 to "", 401 to "").deleteData("teacher"))
        assertEquals(2, accounts.forcedRefreshes)
    }

    @Test
    fun withoutAFreshTokenARefusedDeletionEndsWithTheReason() = runTest {
        accounts.refreshedToken = AccountError.SessionExpired.left()

        assertEquals(TransportError.SignInNeeded.left(), answering(401 to "").deleteData("teacher"))

        assertEquals(listOf(delete), sent())
    }

    @Test
    fun aFailedMarkerIsLookedUp() = runTest {
        listOf(401 to "", 403 to "", 300 to "", 500 to "", null).forEach { failure ->
            assertEquals(Unit.right(), answering(failure, marked).mark("teacher"), "$failure")
            assertEquals(listOf(write, read), sent(), "$failure")
        }
        assertEquals(0, accounts.forcedRefreshes, "a marker which is there says nothing about the token")
    }

    @Test
    fun aFailedMarkerWhichIsNotThereKeepsItsReason() = runTest {
        assertEquals(TransportError.Unreachable.left(), answering(500 to "", notMarked).mark("teacher"))
        assertEquals(TransportError.BadAnswer.left(), answering(300 to "", notMarked).mark("teacher"))
        assertEquals(TransportError.BadAnswer.left(), answering(300 to "", null).mark("teacher"))
        assertEquals(TransportError.Unreachable.left(), answering(null, null).mark("teacher"))
        requests.clear()

        assertEquals(TransportError.Refused.left(), answering(401 to "", notMarked, 401 to "").mark("teacher"))
        assertEquals(listOf(write, read, write), sent())
    }

    @Test
    fun aMarkerRefusedForItsTokenIsWrittenWithTheFreshOne() = runTest {
        accounts.refreshedToken = AccountIdToken("teacher", "fresh").right()

        assertEquals(Unit.right(), answering(401 to "", 401 to "", notMarked, 200 to "1").mark("teacher"))

        assertEquals("fresh", requests.last().url.parameters["auth"])
        assertEquals(listOf(write, read, read, write), sent())
        assertEquals(1, accounts.forcedRefreshes)
    }

    @Test
    fun theMarkerIsReadFromItsNode() = runTest {
        assertEquals(true.right(), answering(marked).isMarked("teacher"))
        assertEquals<Pair<Long?, Long?>>(15_000L to 15_000L, timeouts(requests.single()))
        assertEquals(listOf(read), sent())
        assertEquals(false.right(), answering(notMarked).isMarked("teacher"))
        assertEquals(TransportError.BadAnswer.left(), answering(200 to "<html>").isMarked("teacher"))
        assertEquals(TransportError.Unreachable.left(), answering(503 to "").isMarked("teacher"))
    }

    @Test
    fun withoutATokenNothingIsSent() = runTest {
        accounts.token = AccountError.SessionExpired.left()
        val server = answering()

        assertEquals(TransportError.SignInNeeded.left(), server.isMarked("teacher"))
        assertEquals(TransportError.SignInNeeded.left(), server.mark("teacher"))
        assertEquals(TransportError.SignInNeeded.left(), server.deleteData("teacher"))

        assertEquals(emptyList(), sent())
        assertEquals(0, accounts.forcedRefreshes)
    }
}
