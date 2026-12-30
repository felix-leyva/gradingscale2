
import com.github.gmazzo.buildconfig.BuildConfigExtension
import com.google.gson.Gson
import com.google.gson.JsonObject
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Data class to hold Firebase configuration values
 */
data class FirebaseConfigData(
    val appId: String = "",
    val projectId: String = "",
    val apiKey: String = ""
)

/**
 * The google-services.json of this build's environment, or null without a usable one. [packageName] is the published
 * application id.
 *
 * Production takes androidApp/google-services.json, then the GOOGLE_SERVICES variable: the task
 * `:androidApp:checkAndCreateGoogleServices` never overwrites the file, and writes it only during execution, after this
 * is read. Development never looks at that file: it takes the variable, then the file of the development folder.
 */
fun Project.googleServicesJson(packageName: String): String? {
    val environment = buildEnvironment()
    val variable = providers.environmentVariable("GOOGLE_SERVICES").orNull?.takeIf { it.isNotBlank() }
    fun textOf(path: String) =
        providers.fileContents(rootProject.layout.projectDirectory.file(path)).asText.orNull
    val json = when (environment) {
        BuildEnvironment.Development -> variable ?: textOf(developmentFile("google-services.json").path)
        BuildEnvironment.Production -> textOf("androidApp/google-services.json") ?: variable
    }
    return googleServicesFor(environment, json, packageName)
}

/** Sets the Firebase BuildConfig fields, which desktop reads, for the app with the published id [packageName]. */
fun Project.configureFirebaseBuildConfig(packageName: String) {
    val clientName = buildEnvironment().nameOf(packageName)

    extensions.configure<BuildConfigExtension> {
        className("BuildResources")
        packageName("de.felixlf.gradingscale2")

        // Read during configuration. Gradle tracks the file and the variable as configuration cache inputs,
        // so changing either one reconfigures the build.
        parseFirebaseConfig(googleServicesJson(packageName), clientName).let { config ->
            buildConfigField("String", "FIREBASE_APP_ID", "\"${config.appId}\"")
            buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${config.projectId}\"")
            buildConfigField("String", "FIREBASE_API_KEY", "\"${config.apiKey}\"")
        }
    }
}

/**
 * Reads the app [packageName] from google-services.json. Warnings never include the content, which holds the API key.
 */
private fun parseFirebaseConfig(googleServicesJson: String?, packageName: String): FirebaseConfigData {
    if (googleServicesJson.isNullOrBlank()) {
        println("Warning: no usable google-services.json or GOOGLE_SERVICES for this environment")
        return FirebaseConfigData()
    }
    return try {
        val json = Gson().fromJson(googleServicesJson, JsonObject::class.java)
        val client = checkNotNull(googleClientOf(json, packageName))
        FirebaseConfigData(
            appId = client.get("client_info").asJsonObject.get("mobilesdk_app_id").asString,
            projectId = json.getAsJsonObject("project_info").get("project_id").asString,
            apiKey = client.getAsJsonArray("api_key").first().asJsonObject.get("current_key").asString
        )
    } catch (e: Exception) {
        // The exception message can quote the content, so only its type is printed.
        println("Warning: Failed to parse Firebase configuration: ${e.javaClass.simpleName}")
        FirebaseConfigData()
    }
}
