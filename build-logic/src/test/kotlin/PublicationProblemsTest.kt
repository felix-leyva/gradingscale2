import kotlin.test.Test
import kotlin.test.assertEquals

class PublicationProblemsTest {
    private val published = "de.example.app"
    private val database = "https://demo.europe-west1.firebasedatabase.app"
    private val webApp = "https://app.example.com"

    private val unsigned = "release signing is not configured"
    private val noBase = "GRADINGSCALE_BASE_URL"
    private val noShared = "GRADINGSCALE_SHARED_URL"
    private val noWebApp = "GRADINGSCALE_WEB_APP_URL"
    private val noGoogleClient = "google-services.json"

    @Test
    fun `a complete build may go to Play with and without accounts`() {
        assertProblems(problems(hasAccounts = false))
        assertProblems(problems(hasAccounts = true))
    }

    @Test
    fun `every build is signed and has the catalogue`() {
        listOf(true, false).forEach { hasAccounts ->
            assertProblems(problems(hasAccounts, isSigned = false), unsigned)
            assertProblems(problems(hasAccounts, baseUrl = " "), noBase)
        }
    }

    @Test
    fun `without accounts nothing of theirs is asked for`() {
        assertProblems(problems(hasAccounts = false, sharedUrl = "", webAppUrl = "", googleServices = null))
    }

    @Test
    fun `with accounts all that is missing is named at once`() {
        assertProblems(
            problems(hasAccounts = true, isSigned = false, baseUrl = "", sharedUrl = "", webAppUrl = "", googleServices = null),
            unsigned,
            noBase,
            noShared,
            noWebApp,
            noGoogleClient,
        )
        assertProblems(problems(hasAccounts = true, sharedUrl = " "), noShared)
    }

    /** The cases of `GoogleReturnAddressTest` in `:data:authFirebase`. */
    @Test
    fun `the web app has a plain https address`() {
        listOf(webApp, "$webApp/", " $webApp ", "$webApp/app").forEach {
            assertProblems(problems(hasAccounts = true, webAppUrl = it))
        }
        listOf(
            "",
            " ",
            "app.example.com",
            "http://app.example.com",
            "https://",
            "https:app.example.com",
            "$webApp?a=b",
            "$webApp#a",
            "https://user@app.example.com",
            "https://app example.com",
        ).forEach { assertProblems(problems(hasAccounts = true, webAppUrl = it), noWebApp) }
    }

    @Test
    fun `Google's web client belongs to the published app`() {
        val web = oauthClient(type = 3)
        val android = oauthClient(type = 1)

        assertProblems(problems(hasAccounts = true, googleServices = json(client("de.example.foreign"), client(published, android, web))))
        listOf(
            null,
            "",
            "nonsense",
            "[]",
            "{}",
            """{"client":[{}]}""",
            json(client("de.example.foreign", web)),
            json(client("de.example.foreign", web), client(published)),
            json(client("$published.dev", web), client(published, android)),
            json(client(published, oauthClient(type = 3, id = " "))),
            json(client(published, """{"client_type":3}""")),
            """{"client":[{"client_info":{"android_client_info":{"package_name":"$published"}}}]}""",
        ).forEach { assertProblems(problems(hasAccounts = true, googleServices = it), noGoogleClient) }
    }

    /** CI logs are public. */
    @Test
    fun `no value is in a message`() {
        val messages = problems(hasAccounts = true, isSigned = false, webAppUrl = "http://secret.example", googleServices = "secret")

        assertEquals(3, messages.size)
        assertEquals(emptyList(), messages.filter { "secret" in it })
    }

    private fun assertProblems(actual: List<String>, vararg expectedStarts: String) {
        assertEquals(expectedStarts.size, actual.size, "$actual")
        expectedStarts.zip(actual).forEach { (start, problem) -> assertEquals(start, problem.take(start.length)) }
    }

    private fun problems(
        hasAccounts: Boolean,
        isSigned: Boolean = true,
        baseUrl: String = database,
        sharedUrl: String = database,
        webAppUrl: String = webApp,
        googleServices: String? = json(client(published, oauthClient(type = 3))),
    ) = publicationProblems(isSigned, EnvironmentValues(baseUrl, sharedUrl, webAppUrl, ""), hasAccounts, googleServices, published)

    private fun oauthClient(type: Int, id: String = "1-a.apps.googleusercontent.com") = """{"client_id":"$id","client_type":$type}"""

    private fun client(packageName: String, vararg oauthClients: String) =
        """{"client_info":{"android_client_info":{"package_name":"$packageName"}},"oauth_client":[${oauthClients.joinToString(",")}]}"""

    private fun json(vararg clients: String) = """{"client":[${clients.joinToString(",")}]}"""
}
