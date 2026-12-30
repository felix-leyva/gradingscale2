import java.io.StringReader
import java.net.URI
import java.net.URISyntaxException
import java.util.Properties
import org.gradle.api.Project

private const val BASE_URL = "GRADINGSCALE_BASE_URL"
private const val SHARED_URL = "GRADINGSCALE_SHARED_URL"
private const val WEB_APP_URL = "GRADINGSCALE_WEB_APP_URL"
private const val TEST_ACCOUNTS = "GRADINGSCALE_TEST_ACCOUNTS"

/**
 * An environment variable wins over the file, a blank one does not. Development never looks into [localProperties],
 * which holds the production addresses and is read by older branches too.
 */
internal fun environmentValuesOf(
    environment: BuildEnvironment,
    variables: Map<String, String>,
    developmentFile: Map<String, String>,
    localProperties: Map<String, String>,
): EnvironmentValues {
    val file = if (environment == BuildEnvironment.Development) developmentFile else localProperties
    fun value(name: String) = variables[name]?.takeIf { it.isNotBlank() } ?: file[name]
    return EnvironmentValues(
        baseUrl = DatabaseAddress.require(environment, BASE_URL, value(BASE_URL)),
        sharedUrl = DatabaseAddress.require(environment, SHARED_URL, value(SHARED_URL)),
        webAppUrl = webAppUrlOf(environment, value(WEB_APP_URL)),
        // Real addresses: they never get into an app that is handed out.
        testAccounts = if (environment == BuildEnvironment.Development) value(TEST_ACCOUNTS).orEmpty().trim() else "",
    )
}

/** The addresses this build may talk to, checked against its environment, and the accounts it may change. */
fun Project.environmentValues(): EnvironmentValues {
    val environment = buildEnvironment()
    val isDevelopment = environment == BuildEnvironment.Development
    return environmentValuesOf(
        environment = environment,
        variables = listOf(BASE_URL, SHARED_URL, WEB_APP_URL, TEST_ACCOUNTS)
            .mapNotNull { name -> providers.environmentVariable(name).orNull?.let { name to it } }
            .toMap(),
        developmentFile = if (isDevelopment) propertiesIn(developmentFile("environment.properties").path) else emptyMap(),
        localProperties = if (isDevelopment) emptyMap() else propertiesIn("local.properties"),
    )
}

/**
 * The sign-in page of a deployed web app would hand a development app a sign-in made for production, and a production
 * app must not take its sign-in from whatever listens on the teacher's computer.
 */
private fun webAppUrlOf(environment: BuildEnvironment, address: String?): String {
    val trimmed = address.orEmpty().trim()
    require(trimmed.isEmpty() || environment == BuildEnvironment.Production || isOnThisComputer(trimmed)) {
        "$WEB_APP_URL must be an address of this computer in a development build"
    }
    require(environment == BuildEnvironment.Development || !isOnThisComputer(trimmed)) {
        "$WEB_APP_URL must not be an address of this computer in a production build"
    }
    return trimmed
}

private fun isOnThisComputer(address: String): Boolean =
    try {
        ThisComputer.isHostOf(URI(address))
    } catch (_: URISyntaxException) {
        false
    }

private fun Project.propertiesIn(path: String): Map<String, String> {
    val text = providers.fileContents(rootProject.layout.projectDirectory.file(path)).asText.orNull ?: return emptyMap()
    return Properties().apply { load(StringReader(text)) }.entries.associate { "${it.key}" to "${it.value}" }
}
