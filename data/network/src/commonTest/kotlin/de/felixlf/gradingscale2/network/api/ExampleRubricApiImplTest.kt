package de.felixlf.gradingscale2.network.api

import arrow.core.Either
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import de.felixlf.gradingscale2.entities.network.BaseUrlProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ExampleRubricApiImplTest {
    private val requested = mutableListOf<String>()

    private suspend fun answer(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        baseUrl: String = "https://something.example/",
    ): Either<RemoteError, ImmutableList<ExampleRubric>> = api(baseUrl) { respondText -> respondText(body, status) }.rubrics("es")

    private fun api(
        baseUrl: String = "https://something.example/",
        answer: suspend (respondText: suspend (String, HttpStatusCode) -> Answer) -> Answer,
    ): ExampleRubricApiImpl {
        val engine = MockEngine { request ->
            requested += request.url.toString()
            val (body, status) = answer(::Answer)
            respond(content = body, status = status)
        }
        return ExampleRubricApiImpl(
            httpClient = HttpClient(engine),
            baseUrlProvider = object : BaseUrlProvider {
                override val baseApiUrl = baseUrl
            },
        )
    }

    private data class Answer(val body: String, val status: HttpStatusCode)

    private fun entry(name: String, order: Int, weight: Int = 100, extra: String = ""): String =
        """{"order":$order,"name":"$name",$extra"levels":[{"name":"Good","start":50},{"name":"Not yet","start":0}],""" +
            """"criteria":[{"name":"Effort","weight":$weight,"texts":["Much","Little"]}]}"""

    @Test
    fun `one language is read with one request`() = runTest {
        val result = answer("""{"teamwork":${entry("Trabajo en equipo", order = 3)}}""")

        assertEquals(listOf("https://something.example/exampleRubrics/v1/es.json"), requested)
        assertEquals(
            persistentListOf(
                ExampleRubric(
                    order = 3,
                    name = "Trabajo en equipo",
                    levels = persistentListOf(ExampleRubric.Level("Good", 50), ExampleRubric.Level("Not yet", 0)),
                    criteria = persistentListOf(ExampleRubric.Criterion("Effort", 100, persistentListOf("Much", "Little"))),
                ),
            ),
            result.getOrNull(),
        )
    }

    @Test
    fun `an address without a slash at the end gives the same request`() = runTest {
        answer("null", baseUrl = "https://something.example")

        assertEquals(listOf("https://something.example/exampleRubrics/v1/es.json"), requested)
    }

    @Test
    fun `a node that was never written is an empty list`() = runTest {
        assertEquals(Either.Right(persistentListOf()), answer("null"))
        assertEquals(Either.Right(persistentListOf()), answer("{}"))
    }

    @Test
    fun `entries that cannot be used are left out and the others stay`() = runTest {
        val body = """{
            "a-number": 7,
            "b-nothing": {},
            "c-weight-99": ${entry("Weight 99", order = 1, weight = 99)},
            "d-good": ${entry("Good one", order = 2)},
            "e-text": "x"
        }"""

        assertEquals(listOf("Good one"), answer(body).getOrNull()?.map { it.name })
    }

    @Test
    fun `the list is in the given order and then by id`() = runTest {
        val body = """{
            "z": ${entry("third", order = 2)},
            "y": ${entry("fourth", order = 5)},
            "b": ${entry("second", order = 2)},
            "x": ${entry("first", order = 1)}
        }"""

        assertEquals(listOf("first", "second", "third", "fourth"), answer(body).getOrNull()?.map { it.name })
    }

    @Test
    fun `a field of a later version is no fault`() = runTest {
        val body = """{"a":${entry("With more", order = 1, extra = """"subject":"Music",""")}}"""

        assertEquals(listOf("With more"), answer(body).getOrNull()?.map { it.name })
    }

    @Test
    fun `an answer that is no object is an error`() = runTest {
        listOf("[1]", "7", "\"text\"", "<html>", "").forEach { body ->
            assertEquals(0, answer(body).leftOrNull()?.code, body)
        }
    }

    @Test
    fun `only 200 to 299 is a success`() = runTest {
        val refused = listOf(199, 300, 401, 404, 500)
        refused.forEach { code ->
            val error = answer("null", HttpStatusCode(code, "Status $code")).leftOrNull()
            assertEquals(code, error?.code)
            assertEquals("Status $code", error?.message)
        }
        listOf(200, 299).forEach { code ->
            assertEquals(Either.Right(persistentListOf()), answer("null", HttpStatusCode(code, "Fine")))
        }
    }

    @Test
    fun `an exception of the network is an error`() = runTest {
        val error = api { throw IllegalStateException("Network unreachable") }.rubrics("es").leftOrNull()

        assertEquals(0, error?.code)
        assertEquals("Network unreachable", error?.message)
    }

    @Test
    fun `a cancellation is passed on`() = runTest {
        assertFailsWith<CancellationException> { api { throw CancellationException("Gone") }.rubrics("es") }
    }
}
