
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
 * Sets the Firebase BuildConfig fields from google-services.json, or else from the GOOGLE_SERVICES variable.
 *
 * The variable is needed because `:androidApp:checkAndCreateGoogleServices` writes the file only during
 * execution (and not at all in desktop-only builds), after these fields are already set.
 */
fun Project.configureFirebaseBuildConfig(googleServicesPath: String = "androidApp/google-services.json") {
    // The file wins, as in the task above, which never overwrites it.
    val googleServicesJson = providers
        .fileContents(rootProject.layout.projectDirectory.file(googleServicesPath))
        .asText
        .orElse(providers.environmentVariable("GOOGLE_SERVICES"))

    extensions.configure<BuildConfigExtension> {
        className("BuildResources")
        packageName("de.felixlf.gradingscale2")

        // Read during configuration. Gradle tracks the file and the variable as configuration cache inputs,
        // so changing either one reconfigures the build.
        parseFirebaseConfig(googleServicesJson.orNull).let { config ->
            buildConfigField("String", "FIREBASE_APP_ID", "\"${config.appId}\"")
            buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${config.projectId}\"")
            buildConfigField("String", "FIREBASE_API_KEY", "\"${config.apiKey}\"")
        }
    }
}

/**
 * Parses the content of google-services.json. Warnings never include the content, which holds the API key.
 */
private fun parseFirebaseConfig(googleServicesJson: String?): FirebaseConfigData {
    if (googleServicesJson.isNullOrBlank()) {
        println("Warning: no Firebase configuration in google-services.json or GOOGLE_SERVICES")
        return FirebaseConfigData()
    }
    return try {
        val json = Gson().fromJson(googleServicesJson, JsonObject::class.java)
        val client = json.getAsJsonArray("client").first().asJsonObject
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
