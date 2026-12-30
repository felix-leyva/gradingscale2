import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * The google-services.json for a build, or null if [json] holds nothing usable. [packageName] is the published
 * application id; production gets the text back as it is.
 *
 * Development loses `firebase_url`, the address of the production database, and gets a client named `….dev`. Until that
 * app is registered it is a copy of the published one without `oauth_client`: those belong to the published app, so
 * Google would refuse the sign-in; without them there is no Google button.
 */
internal fun googleServicesFor(environment: BuildEnvironment, json: String?, packageName: String): String? {
    if (json.isNullOrBlank() || environment == BuildEnvironment.Production) return json?.takeIf { it.isNotBlank() }
    return try {
        val config = Gson().fromJson(json, JsonObject::class.java)
        val developmentName = environment.nameOf(packageName)
        if (googleClientOf(config, developmentName) == null) {
            val published = googleClientOf(config, packageName) ?: return null
            config.getAsJsonArray("client").add(renamed(published, developmentName))
        }
        config.getAsJsonObject("project_info").remove("firebase_url")
        config.toString()
    } catch (_: RuntimeException) {
        // Gson has no common type for "no JSON", "this part is missing" and "it is something else".
        null
    }
}

/** The client of [packageName]; the file lists every app of the project, in any order. */
internal fun googleClientOf(config: JsonObject, packageName: String): JsonObject? =
    (config.getAsJsonArray("client") ?: JsonArray())
        .map { it.asJsonObject }
        .find { packageNameOf(it) == packageName }

private fun androidInfoOf(client: JsonObject): JsonObject? =
    client.getAsJsonObject("client_info")?.getAsJsonObject("android_client_info")

private fun packageNameOf(client: JsonObject): String? = androidInfoOf(client)?.get("package_name")?.asString

private fun renamed(client: JsonObject, packageName: String): JsonObject = client.deepCopy().apply {
    remove("oauth_client")
    androidInfoOf(this)?.addProperty("package_name", packageName)
}
