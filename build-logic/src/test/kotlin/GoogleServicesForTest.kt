import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GoogleServicesForTest {
    private val published = "de.example.app"
    private val development = "de.example.app.dev"

    @Test
    fun `without a client of its own development gets a copy of the published one`() {
        val config = developmentConfig(json("de.example.foreign", published))

        val client = assertNotNull(googleClientOf(config, development))
        assertEquals("id of $published", idOf(client))
        assertFalse(client.has("oauth_client"))
    }

    @Test
    fun `the published client stays as it is`() {
        val client = assertNotNull(googleClientOf(developmentConfig(json("de.example.foreign", published)), published))

        assertEquals("id of $published", idOf(client))
        assertEquals(1, client.getAsJsonArray("oauth_client").size())
    }

    @Test
    fun `the client of the development app is taken once there is one`() {
        val config = developmentConfig(json("de.example.foreign", published, development))

        val client = assertNotNull(googleClientOf(config, development))
        assertEquals("id of $development", idOf(client))
        assertEquals(1, client.getAsJsonArray("oauth_client").size())
        assertEquals(3, config.getAsJsonArray("client").size())
    }

    @Test
    fun `development does not carry the address of the production database`() {
        listOf(json(published), json(published, development)).forEach {
            assertFalse("firebase_url" in googleServicesFor(BuildEnvironment.Development, it, published).orEmpty())
        }
        assertEquals("demo", developmentConfig(json(published)).getAsJsonObject("project_info").get("project_id").asString)
    }

    @Test
    fun `nothing usable`() {
        listOf(null, "", "  ", "nonsense", "{", "[]", "{}", """{"client":[{}]}""", json("de.example.foreign")).forEach {
            assertNull(googleServicesFor(BuildEnvironment.Development, it, published), it)
        }
        listOf(null, "", "  ").forEach { assertNull(googleServicesFor(BuildEnvironment.Production, it, published)) }
    }

    @Test
    fun `production is not changed`() {
        val json = json("de.example.foreign", published)

        assertEquals(json, googleServicesFor(BuildEnvironment.Production, json, published))
    }

    @Test
    fun `the placeholder has the development app and no address, Google client or real project`() {
        val placeholder = placeholderGoogleServices(development)
        val config = Gson().fromJson(placeholder, JsonObject::class.java)

        assertFalse(assertNotNull(googleClientOf(config, development)).has("oauth_client"))
        assertFalse("firebase_url" in placeholder)
        assertEquals("demo-gradingscale", config.getAsJsonObject("project_info").get("project_id").asString)
    }

    private fun developmentConfig(json: String): JsonObject =
        Gson().fromJson(googleServicesFor(BuildEnvironment.Development, json, published), JsonObject::class.java)

    private fun idOf(client: JsonObject): String =
        client.getAsJsonObject("client_info").get("mobilesdk_app_id").asString

    private fun json(vararg packages: String): String {
        val clients = packages.joinToString(",") {
            """{"client_info":{"mobilesdk_app_id":"id of $it","android_client_info":{"package_name":"$it"}},""" +
                """"oauth_client":[{"client_type":3}],"api_key":[{"current_key":"key"}]}"""
        }
        return """{"project_info":{"firebase_url":"https://demo.firebaseio.com","project_id":"demo"},"client":[$clients]}"""
    }
}
