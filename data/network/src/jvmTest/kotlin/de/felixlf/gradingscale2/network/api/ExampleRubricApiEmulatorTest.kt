package de.felixlf.gradingscale2.network.api

import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.network.BaseUrlProvider
import de.felixlf.gradingscale2.entities.network.ExampleRubricApi
import de.felixlf.gradingscale2.network.di.configureGradingScaleClient
import de.felixlf.gradingscale2.network.sharing.SharingTestTokens
import de.felixlf.gradingscale2.network.sync.EmulatorSyncTestServer
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** The client, configured as in the app, against the committed rules and the file the owner uploads. */
class ExampleRubricApiEmulatorTest {
    /** The rules are named by the test task; the data file lies beside them. */
    private val data = Json.parseToJsonElement(
        File(System.getProperty("rtdb.rules")).resolveSibling("catalogue/exampleRubrics.v1.json").readText(),
    ).jsonObject

    @Test
    fun anAnonymousSessionReadsEveryExampleOfEachLanguage() = examples(SharingTestTokens(UID)) {
        assertEquals(setOf("de", "en", "es"), data.keys)
        data.keys.forEach { language ->
            val loaded = rubrics(language).getOrNull()
            assertEquals(data.getValue(language).jsonObject.size, loaded?.size, language)
            assertEquals(loaded?.sortedBy { it.order }, loaded, language)
        }
    }

    @Test
    fun aLanguageWithoutExamplesIsEmpty() = examples(SharingTestTokens(UID)) {
        assertEquals(0, rubrics("fr").getOrNull()?.size)
    }

    @Test
    fun withoutASessionTheExamplesAreRefused() = examples(SharingTestTokens(UID, hasToken = false, canCreate = false)) {
        assertEquals(401, rubrics("en").leftOrNull()?.code)
    }

    /** On a real dispatcher: virtual time would fire timeouts while real I/O is still under way. */
    private fun examples(tokens: AuthTokenProvider, test: suspend ExampleRubricApi.() -> Unit) = runTest {
        withContext(Dispatchers.Default) {
            withTimeout(60.seconds) {
                val server = EmulatorSyncTestServer.create().also { it.write("exampleRubrics/v1", data) }
                HttpClient { configureGradingScaleClient(tokens) }.use { client -> api(client, server).test() }
            }
        }
    }

    private fun api(client: HttpClient, server: EmulatorSyncTestServer): ExampleRubricApi = ExampleRubricApiImpl(
        httpClient = client,
        baseUrlProvider = object : BaseUrlProvider {
            override val baseApiUrl = server.databaseUrl
        },
    )

    private companion object {
        const val UID = "visitor"
    }
}
