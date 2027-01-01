import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class WebAccountProblemsTest {
    private val database = "https://demo.europe-west1.firebasedatabase.app"
    private val clientId = "123456789-abc0def.apps.googleusercontent.com"

    private val noShared = listOf("GRADINGSCALE_SHARED_URL")
    private val noConfig = listOf("composeApp/src/wasmJsMain/resources/firebase-config.js")

    @Test
    fun `a build with both may be published`() {
        listOf(
            config("""googleClientId: "$clientId""""),
            config("""googleClientId: '$clientId',"""),
            config(""""googleClientId" : " $clientId ","""),
            // The real one after a commented one, and after an address, whose "//" is no comment.
            config("// googleClientId: \"YOUR_ID\"\n    googleClientId: \"$clientId\""),
            """firebase.initializeApp({x:"https://a.example",googleClientId:"$clientId"});""",
        ).forEach { assertEquals(emptyList(), problems(firebaseConfig = it), it) }
    }

    @Test
    fun `without the shared database`() {
        listOf("", " ").forEach { assertEquals(noShared, problems(sharedUrl = it)) }
    }

    @Test
    fun `without Google's client id`() {
        listOf(
            null,
            "",
            config(""),
            config("""googleClientId: """""),
            config("""googleClientId: "YOUR_GOOGLE_CLIENT_ID.apps.googleusercontent.com""""),
            config("""googleClientId: "123456789-abc""""),
            config("""otherGoogleClientId: "$clientId""""),
            config("""// googleClientId: "$clientId""""),
            config("""projectId: "demo", // googleClientId: "$clientId""""),
            config("/* was:\n googleClientId: \"$clientId\" */"),
        ).forEach { assertEquals(noConfig, problems(firebaseConfig = it), it) }
    }

    @Test
    fun `the template is not taken for a filled one`() {
        val template = File("../composeApp/src/jsMain/resources/firebase-config.js.template").readText()

        assertEquals(noConfig, problems(firebaseConfig = template))
        assertEquals(emptyList(), problems(firebaseConfig = template.replace("YOUR_GOOGLE_CLIENT_ID", "123456789-abc")))
    }

    @Test
    fun `with the client id of another project`() {
        listOf("987654321", "12345678").forEach { other ->
            val mixed = config("""messagingSenderId: "$other", googleClientId: "$clientId"""")

            assertEquals(noConfig, problems(firebaseConfig = mixed), other)
        }
        val matching = config("""messagingSenderId: "123456789", googleClientId: "$clientId"""")

        assertEquals(emptyList(), problems(firebaseConfig = matching))
    }

    @Test
    fun `both are named at once`() {
        assertEquals(noShared + noConfig, problems(sharedUrl = "", firebaseConfig = null))
    }

    /** The first word of each: what is missing. */
    private fun problems(sharedUrl: String = database, firebaseConfig: String? = config("""googleClientId: "$clientId"""")) =
        webAccountProblems(sharedUrl, firebaseConfig).map { it.substringBefore(" ") }

    private fun config(line: String) = "const firebaseConfig = {\n    apiKey: \"key\",\n    $line\n};\n"
}
