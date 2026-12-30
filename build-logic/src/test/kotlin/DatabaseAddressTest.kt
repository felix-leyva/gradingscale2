import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DatabaseAddressTest {
    private val cases = Gson().fromJson(
        File(System.getProperty("gradingscale.databaseAddresses")).readText(),
        JsonObject::class.java,
    )

    @Test
    fun `the cases shared with the scripts`() {
        val expected = mapOf(
            "development" to BuildEnvironment.Development,
            "production" to BuildEnvironment.Production,
            "neither" to null,
        )

        assertEquals(expected.keys, cases.keySet())
        expected.forEach { (group, environment) ->
            val addresses = addressesOf(group)
            assertTrue(addresses.isNotEmpty())
            addresses.forEach { assertEquals(environment, DatabaseAddress.environmentOf(it), it) }
        }
    }

    @Test
    fun `an address goes only into a build of its environment`() {
        val development = " https://demo-x-test.firebaseio.com/ "
        val production = "https://demo-x-eu.firebaseio.com"

        assertEquals(development.trim(), DatabaseAddress.require(BuildEnvironment.Development, "NAME", development))
        assertEquals(production, DatabaseAddress.require(BuildEnvironment.Production, "NAME", production))
        assertRefused(BuildEnvironment.Development, production)
        assertRefused(BuildEnvironment.Production, development)
        BuildEnvironment.entries.forEach { assertRefused(it, "https://demo-secret.example.com") }
    }

    @Test
    fun `no address is allowed`() {
        BuildEnvironment.entries.forEach { environment ->
            listOf(null, "", "  ").forEach { assertEquals("", DatabaseAddress.require(environment, "NAME", it)) }
        }
    }

    private fun assertRefused(environment: BuildEnvironment, address: String) {
        val message = assertFailsWith<IllegalArgumentException> {
            DatabaseAddress.require(environment, "NAME", address)
        }.message.orEmpty()

        assertContains(message, "NAME")
        assertFalse("demo" in message, message)
    }

    private fun addressesOf(group: String) = cases.getAsJsonArray(group).map { it.asString }
}
