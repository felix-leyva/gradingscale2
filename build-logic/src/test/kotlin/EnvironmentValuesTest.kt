import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class EnvironmentValuesTest {
    private val base = "GRADINGSCALE_BASE_URL"
    private val shared = "GRADINGSCALE_SHARED_URL"
    private val webApp = "GRADINGSCALE_WEB_APP_URL"
    private val testAccounts = "GRADINGSCALE_TEST_ACCOUNTS"
    private val test = "https://demo-x-test.firebaseio.com"
    private val otherTest = "https://demo-y-test.firebaseio.com"
    private val production = "https://demo-x.firebaseio.com"
    private val otherProduction = "https://demo-y.firebaseio.com"

    @Test
    fun `development is the default`() {
        assertEquals(BuildEnvironment.Development, buildEnvironmentOf(commandLine = null, anySource = null))
        assertEquals(BuildEnvironment.Development, buildEnvironmentOf(commandLine = null, anySource = "development"))
    }

    @Test
    fun `the command line decides`() {
        assertEquals(BuildEnvironment.Production, buildEnvironmentOf("production", "production"))
        assertEquals(BuildEnvironment.Development, buildEnvironmentOf("development", "production"))
    }

    @Test
    fun `production from another source is refused`() {
        val error = assertFailsWith<IllegalArgumentException> { buildEnvironmentOf(null, "production") }

        assertContains(error.message.orEmpty(), "pass -Pgradingscale.env=production on the command line")
    }

    @Test
    fun `any other text is refused`() {
        listOf("Production", "PRODUCTION", "prod", "", " production").forEach { name ->
            assertFailsWith<IllegalArgumentException>(name) { buildEnvironmentOf(name, name) }
            assertFailsWith<IllegalArgumentException>(name) { buildEnvironmentOf(null, name) }
        }
    }

    @Test
    fun `a variable wins over the file, a blank one does not`() {
        val variables = mapOf(base to otherTest, shared to " ")
        val file = mapOf(base to test, shared to test)

        val values = development(variables, file)

        assertEquals(otherTest, values.baseUrl)
        assertEquals(test, values.sharedUrl)
    }

    @Test
    fun `development ignores local properties`() {
        val values = environmentValuesOf(
            BuildEnvironment.Development,
            variables = emptyMap(),
            developmentFile = emptyMap(),
            localProperties = mapOf(base to production, shared to production, webApp to "https://demo.example.com"),
        )

        assertEquals(listOf("", "", ""), listOf(values.baseUrl, values.sharedUrl, values.webAppUrl))
    }

    @Test
    fun `production reads the variable, then local properties, never the development file`() {
        val values = environmentValuesOf(
            BuildEnvironment.Production,
            variables = mapOf(shared to otherProduction),
            developmentFile = mapOf(base to test, shared to test, webApp to "http://localhost:8099"),
            localProperties = mapOf(base to production, webApp to "https://demo.example.com"),
        )

        assertEquals(production, values.baseUrl)
        assertEquals(otherProduction, values.sharedUrl)
        assertEquals("https://demo.example.com", values.webAppUrl)
    }

    @Test
    fun `an address of the other environment is refused wherever it comes from`() {
        listOf(base, shared).forEach { name ->
            assertRefused(name) { development(variables = mapOf(name to production)) }
            assertRefused(name) { development(file = mapOf(name to production)) }
            assertRefused(name) {
                environmentValuesOf(BuildEnvironment.Production, mapOf(name to test), emptyMap(), emptyMap())
            }
            assertRefused(name) {
                environmentValuesOf(BuildEnvironment.Production, emptyMap(), emptyMap(), mapOf(name to test))
            }
        }
    }

    @Test
    fun `the web app of a development build is on this computer`() {
        listOf("http://localhost:8099", "http://127.0.0.1:8099/").forEach {
            assertEquals(it, development(file = mapOf(webApp to it)).webAppUrl)
        }
        listOf("https://demo.example.com", "http://localhost.example.com", "http://localhost@example.com", "nonsense", "a b")
            .forEach { address -> assertRefused(webApp) { development(file = mapOf(webApp to address)) } }
    }

    @Test
    fun `the web app of a production build is not on this computer`() {
        listOf("http://localhost:8099", "https://LOCALHOST", "http://127.0.0.1:8099/", "http://10.0.2.2", "http://[::1]:8099")
            .forEach { address ->
                val error = assertFailsWith<IllegalArgumentException>(address) {
                    environmentValuesOf(BuildEnvironment.Production, mapOf(webApp to address), emptyMap(), emptyMap())
                }

                assertContains(error.message.orEmpty(), webApp)
                assertFalse(address in error.message.orEmpty(), address)
            }
    }

    @Test
    fun `the test accounts of development come from the variable, then the file`() {
        val file = mapOf(testAccounts to " file@example.org, uid ")

        assertEquals("file@example.org, uid", development(file = file).testAccounts)
        assertEquals("file@example.org, uid", development(mapOf(testAccounts to " "), file).testAccounts)
        assertEquals("variable@example.org", development(mapOf(testAccounts to "variable@example.org"), file).testAccounts)
        assertEquals("", development().testAccounts)
    }

    @Test
    fun `a production build holds no test accounts`() {
        val listed = mapOf(testAccounts to "test@example.org")

        assertEquals("", environmentValuesOf(BuildEnvironment.Production, listed, listed, listed).testAccounts)
    }

    private fun development(variables: Map<String, String> = emptyMap(), file: Map<String, String> = emptyMap()) =
        environmentValuesOf(BuildEnvironment.Development, variables, file, localProperties = emptyMap())

    private fun assertRefused(name: String, build: () -> EnvironmentValues) {
        assertContains(assertFailsWith<IllegalArgumentException> { build() }.message.orEmpty(), name)
    }
}
