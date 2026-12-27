package de.felixlf.gradingscale2.network.api

import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.models.remote.GradeDTO
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.network.BaseUrlProvider
import de.felixlf.gradingscale2.entities.network.GradeScaleApi
import de.felixlf.gradingscale2.network.di.configureGradingScaleClient
import de.felixlf.gradingscale2.network.sharing.SharingTestTokens
import de.felixlf.gradingscale2.network.sync.EmulatorSyncTestServer
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** The catalogue client, configured as in the app, against the committed rules of the database emulator. */
class GradeScaleApiEmulatorTest {

    @Test
    fun anAnonymousSessionReadsTheListAndAScale() {
        val tokens = SharingTestTokens(UID)

        catalogue(tokens) {
            assertEquals(LIST, countriesAndGrades().getOrNull())
            assertEquals(SCALE, gradeScaleWithName("Germany", NAME).getOrNull())
        }
        assertEquals(0, tokens.refreshes)
    }

    @Test
    fun withoutASessionTheCatalogueIsRefused() = catalogue(SharingTestTokens(UID, hasToken = false, canCreate = false)) {
        assertEquals(401, countriesAndGrades().leftOrNull()?.code)
        assertEquals(401, gradeScaleWithName("Germany", NAME).leftOrNull()?.code)
    }

    @Test
    fun aSessionCreatedAfterTheRefusalReadsTheList() {
        val tokens = SharingTestTokens(UID, hasToken = false)

        catalogue(tokens) { assertEquals(LIST, countriesAndGrades().getOrNull()) }
        assertEquals(1, tokens.refreshes)
    }

    /** On a real dispatcher: virtual time would fire timeouts while real I/O is still under way. */
    private fun catalogue(tokens: AuthTokenProvider, test: suspend GradeScaleApi.() -> Unit) = runTest {
        withContext(Dispatchers.Default) {
            withTimeout(60.seconds) {
                val server = seededServer()
                HttpClient { configureGradingScaleClient(tokens) }.use { client -> api(client, server).test() }
            }
        }
    }

    private suspend fun seededServer(): EmulatorSyncTestServer = EmulatorSyncTestServer.create().also { server ->
        server.write("countriesAndGrades", Json.parseToJsonElement("""{"Germany":["IHK","$NAME"]}"""))
        server.write(
            "gradeScales",
            Json.parseToJsonElement(
                """{"Germany_IHK":{"country":"Germany","gradeScaleName":"IHK","grades":[]},
                   |"Germany_$NAME":{"country":"Germany","gradeScaleName":"$NAME",
                   |"grades":[{"gradeName":"1","percentage":0.95},{"gradeName":"2","percentage":0.8}]}}
                """.trimMargin(),
            ),
        )
    }

    private fun api(client: HttpClient, server: EmulatorSyncTestServer): GradeScaleApi = GradeScaleApiImpl(
        httpClient = client,
        baseUrlProvider = object : BaseUrlProvider {
            override val baseApiUrl = server.databaseUrl
        },
    )

    private companion object {
        const val UID = "visitor"
        const val NAME = "Französisch, Spanisch, Russisch"
        val LIST = listOf(CountryGradingScales("Germany", listOf("IHK", NAME)))
        val SCALE = GradeScaleDTO(NAME, "Germany", listOf(GradeDTO("1", 0.95), GradeDTO("2", 0.8)))
    }
}
