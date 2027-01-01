package de.felixlf.gradingscale2.network.sync

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.sync.DeviceEntryEncoder
import de.felixlf.gradingscale2.entities.sync.StudentDataTermsEncoder
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.network.di.FirebaseAuthPlugin
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.pluginOrNull
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RtdbSyncTransportTest {
    private val requests = mutableListOf<HttpRequestData>()
    private val accounts = FakeAccountService.signedIn("teacher")
    private val batch = FrozenBatch(id = "b", seq = 1, body = """{"meta/lastWrite":{".sv":"timestamp"}}""")

    private val device = DeviceDescription("Pixel 8", DeviceKind.Phone)

    private fun client(answer: MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) = HttpClient(
        MockEngine { request ->
            requests += request
            answer(request)
        },
    ) { configureSyncClient() }

    private fun transport(answer: MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        RtdbSyncTransport(client(answer), "https://example.test/?ns=spare", "teacher", "phone", accounts)

    private fun answering(status: Int, body: String = "null") = transport { respond(body, HttpStatusCode.fromValue(status)) }

    private fun timeouts(request: HttpRequestData) =
        request.getCapabilityOrNull(HttpTimeoutCapability)!!.let { it.requestTimeoutMillis to it.socketTimeoutMillis }

    @Test
    fun aPushSendsTheFrozenBodyUnchanged() = runTest {
        val outcome = answering(200).push(batch)

        val request = requests.single()
        assertEquals(PushOutcome.Committed, outcome)
        assertEquals(HttpMethod.Patch, request.method)
        assertEquals("/users/teacher.json", request.url.encodedPath)
        assertEquals("spare", request.url.parameters["ns"])
        assertEquals(accounts.token.getOrNull()?.value, request.url.parameters["auth"])
        assertEquals(batch.body, (request.body as TextContent).text)
        assertEquals(ContentType.Application.Json, request.body.contentType)
        assertNull(request.headers[HttpHeaders.Accept])
        assertEquals<Pair<Long?, Long?>>(120_000L to 60_000L, timeouts(request))
    }

    @Test
    fun onlyAStatusWhichMeansNothingWasWrittenIsARefusal() = runTest {
        listOf(400, 401, 403, 413).forEach { assertEquals(PushOutcome.Refused, answering(it).push(batch), "$it") }
        listOf(307, 404, 408, 409, 429, 500, 503).forEach { assertEquals(PushOutcome.Unclear, answering(it).push(batch), "$it") }
        assertEquals(PushOutcome.Committed, answering(204).push(batch))
    }

    @Test
    fun aRequestWhichFailsIsUnclear() = runTest {
        assertEquals(PushOutcome.Unclear, transport { throw IllegalStateException("https://example.test/?auth=x") }.push(batch))
        assertEquals(PushOutcome.Unclear, transport { throw CancellationException("the engine gave up") }.push(batch))
    }

    @Test
    fun aPullAsksForTheRangeInTheOrderOfTheWrites() = runTest {
        answering(200).pull(since = 5, until = 9, limit = 2000)

        val url = requests.single().url
        assertEquals("/users/teacher/rows.json", url.encodedPath)
        assertEquals("\"updatedAt\"", url.parameters["orderBy"])
        assertEquals("5", url.parameters["startAt"])
        assertEquals("9", url.parameters["endAt"])
        assertEquals("2000", url.parameters["limitToFirst"])
        assertEquals<Pair<Long?, Long?>>(120_000L to 60_000L, timeouts(requests.single()))
    }

    @Test
    fun theSmallReadsHaveTheirOwnAddressesAndShortLimits() = runTest {
        val transport = answering(200)

        transport.meta()
        transport.config()
        transport.isAccountDeleting()

        assertEquals(
            listOf("/users/teacher/meta.json", "/config/sync.json", "/accountState/teacher.json"),
            requests.map { it.url.encodedPath },
        )
        requests.forEach { assertEquals<Pair<Long?, Long?>>(15_000L to 15_000L, timeouts(it)) }
    }

    @Test
    fun aFailedReadSaysWhatCanBeDone() = runTest {
        val expected = mapOf(
            401 to TransportError.Refused,
            403 to TransportError.Refused,
            408 to TransportError.Unreachable,
            429 to TransportError.Unreachable,
            500 to TransportError.Unreachable,
            503 to TransportError.Unreachable,
            400 to TransportError.BadAnswer,
            404 to TransportError.BadAnswer,
        )

        expected.forEach { (status, error) -> assertEquals(error.left(), answering(status).meta(), "$status") }
        assertEquals(TransportError.BadAnswer.left(), answering(200, "<html>").meta())
        assertEquals(TransportError.Unreachable.left(), transport { throw IllegalStateException("offline") }.meta())
    }

    @Test
    fun theDeviceEntryIsOneSmallPatchOfTheAccount() = runTest {
        assertEquals(Unit.right(), answering(200).writeOwnDevice(device))

        val request = requests.single()
        assertEquals(HttpMethod.Patch, request.method)
        assertEquals("/users/teacher.json", request.url.encodedPath)
        assertEquals(accounts.token.getOrNull()?.value, request.url.parameters["auth"])
        assertEquals(DeviceEntryEncoder.body("phone", device), (request.body as TextContent).text)
        assertEquals(ContentType.Application.Json, request.body.contentType)
        assertEquals<Pair<Long?, Long?>>(15_000L to 15_000L, timeouts(request))
    }

    @Test
    fun aDeviceEntryWhichIsNotWrittenSaysWhy() = runTest {
        assertEquals(TransportError.Refused.left(), answering(401).writeOwnDevice(device))
        assertEquals(TransportError.Unreachable.left(), answering(503).writeOwnDevice(device))
        assertEquals(TransportError.BadAnswer.left(), answering(400).writeOwnDevice(device))
        assertEquals(TransportError.Unreachable.left(), transport { throw IllegalStateException("offline") }.writeOwnDevice(device))
        assertEquals(4, requests.size, "none is sent twice")
    }

    @Test
    fun theAcceptanceOfTheTermsIsOneSmallPatchOfTheAccount() = runTest {
        assertEquals(Unit.right(), answering(200).acceptTerms(3))

        val request = requests.single()
        assertEquals(HttpMethod.Patch, request.method)
        assertEquals("/users/teacher.json", request.url.encodedPath)
        assertEquals(accounts.token.getOrNull()?.value, request.url.parameters["auth"])
        assertEquals(StudentDataTermsEncoder.body(3), (request.body as TextContent).text)
        assertEquals<Pair<Long?, Long?>>(15_000L to 15_000L, timeouts(request))
        assertEquals(TransportError.Refused.left(), answering(401).acceptTerms(3))
        assertEquals(TransportError.Unreachable.left(), answering(503).acceptTerms(3))
    }

    @Test
    fun noTokenNoRequest() = runTest {
        val expected = mapOf(
            AccountError.TooManyAttempts to TransportError.Unreachable,
            AccountError.Unexpected("x") to TransportError.Unreachable,
            AccountError.UserDisabled to TransportError.SignInNeeded,
        )
        val transport = answering(200)

        expected.forEach { (accountError, error) ->
            accounts.token = accountError.left()
            assertEquals(PushOutcome.NotSent(error), transport.push(batch))
            assertEquals(error.left(), transport.config())
            assertEquals(error.left(), transport.writeOwnDevice(device))
            assertEquals(error.left(), transport.acceptTerms(1))
        }
        assertEquals(0, requests.size)
    }

    @Test
    fun theClientNeitherLogsNorAddsAnotherToken() {
        val client = provideSyncHttpClient()

        assertNull(client.pluginOrNull(Logging))
        assertNull(client.pluginOrNull(FirebaseAuthPlugin))
        client.close()
    }
}
